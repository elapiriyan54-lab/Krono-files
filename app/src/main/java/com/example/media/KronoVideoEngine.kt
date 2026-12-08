package com.example.media

import android.content.Context
import android.media.MediaCodecList
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.Tracks
import androidx.media3.common.util.ParsableByteArray
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.FileDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.extractor.DefaultExtractorInput
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.extractor.Extractor
import androidx.media3.extractor.ExtractorInput
import androidx.media3.extractor.ExtractorOutput
import androidx.media3.extractor.PositionHolder
import androidx.media3.extractor.SeekMap
import androidx.media3.extractor.TrackOutput
import androidx.media3.extractor.mp3.Mp3Extractor
import androidx.media3.extractor.ts.AdtsExtractor
import androidx.media3.extractor.ts.DefaultTsPayloadReaderFactory
import androidx.media3.extractor.ts.TsExtractor
import com.example.data.storage.KronoStorageRepository
import java.io.EOFException
import java.io.File

enum class VideoMatrixStatus(val label: String) {
  PASS("OK (PASS)"),
  FALLBACK("FALLBACK (External Player / Recovery)"),
  FAIL("FAIL (Needs Fix)"),
}

enum class VideoExtractorSupport {
  MEDIA3_NATIVE,
  EXTERNAL_FALLBACK_REQUIRED,
}

data class VideoContainerProfile(
  val extension: String,
  val mimeType: String,
  val extractorSupport: VideoExtractorSupport,
  val description: String,
)

data class VideoTracksHealth(
  val hasVideoTracks: Boolean = false,
  val hasSupportedVideoTrack: Boolean = false,
  val hasAudioTracks: Boolean = false,
  val hasSupportedAudioTrack: Boolean = false,
  val hasSubtitleTracks: Boolean = false,
  val videoTrackCount: Int = 0,
  val audioTrackCount: Int = 0,
  val subtitleTrackCount: Int = 0,
  val primaryVideoMime: String? = null,
  val primaryAudioMime: String? = null,
  val unsupportedDetail: String? = null,
) {
  val isAudioOnlyContainer: Boolean
    get() = !hasVideoTracks && hasAudioTracks

  val isVideoOnlyNoAudio: Boolean
    get() = hasVideoTracks && !hasAudioTracks

  val hasUnsupportedVideoCodec: Boolean
    get() = hasVideoTracks && !hasSupportedVideoTrack

  val hasUnsupportedAudioCodec: Boolean
    get() = hasAudioTracks && !hasSupportedAudioTrack

  val shouldOfferExternalFallback: Boolean
    get() = hasUnsupportedVideoCodec || hasUnsupportedAudioCodec

  val shouldKeepOverlayAccessible: Boolean
    get() = hasUnsupportedVideoCodec || hasUnsupportedAudioCodec || isAudioOnlyContainer
}

data class Media3ProbeResult(
  val fileName: String,
  val extension: String,
  val mimeType: String,
  val extractorName: String? = null,
  val trackCount: Int = 0,
  val videoMimes: List<String> = emptyList(),
  val audioMimes: List<String> = emptyList(),
  val textMimes: List<String> = emptyList(),
  val isSeekable: Boolean = false,
  val durationUs: Long = C.TIME_UNSET,
  val samplesRead: Int = 0,
  val errorMessage: String? = null,
  val status: VideoMatrixStatus = VideoMatrixStatus.FAIL,
  val notes: String = "",
)

/**
 * Transparently unwraps 192-byte BDAV MPEG-TS packets (.m2ts/.mts) into standard 188-byte TS packets
 * so Media3's [TsExtractor] plays Blu-ray/AVCHD streams natively with full seeking and zero temp files.
 */
@OptIn(UnstableApi::class)
class BdavM2tsDataSource(
  private val upstream: DataSource,
) : BaseDataSource(/* isNetwork = */ false) {

  class Factory(private val upstreamFactory: DataSource.Factory) : DataSource.Factory {
    override fun createDataSource(): DataSource = BdavM2tsDataSource(upstreamFactory.createDataSource())
  }

  private var activeUri: Uri? = null
  private var bdavMode = false
  private var openedUpstream = false
  private var virtualPos = 0L
  private var remainingBytes = C.LENGTH_UNSET.toLong()
  private var needSkip4 = false
  private val scratch4 = ByteArray(4)

  override fun open(dataSpec: DataSpec): Long {
    activeUri = dataSpec.uri
    val pathLower = dataSpec.uri.toString().lowercase()
    val candidateBdav = pathLower.endsWith(".m2ts") || pathLower.endsWith(".mts")

    if (candidateBdav && detectBdavHeader(dataSpec.uri)) {
      bdavMode = true
      val physTotalLen =
        runCatching {
          val len = upstream.open(DataSpec.Builder().setUri(dataSpec.uri).setPosition(0L).build())
          upstream.close()
          len
        }.getOrDefault(C.LENGTH_UNSET.toLong())

      val virtualTotalLen =
        if (physTotalLen > 0L) (physTotalLen / 192L) * 188L else C.LENGTH_UNSET.toLong()

      virtualPos = dataSpec.position.coerceAtLeast(0L)
      val inPacket = virtualPos % 188L
      val physStart = (virtualPos / 188L) * 192L + 4L + inPacket
      needSkip4 = false

      transferInitializing(dataSpec)
      upstream.open(
        dataSpec.buildUpon()
          .setPosition(physStart)
          .setLength(C.LENGTH_UNSET.toLong())
          .build()
      )
      openedUpstream = true
      transferStarted(dataSpec)

      val availFromVirtual =
        if (virtualTotalLen != C.LENGTH_UNSET.toLong()) (virtualTotalLen - virtualPos).coerceAtLeast(0L)
        else C.LENGTH_UNSET.toLong()
      remainingBytes =
        if (dataSpec.length != C.LENGTH_UNSET.toLong()) {
          if (availFromVirtual != C.LENGTH_UNSET.toLong()) minOf(dataSpec.length, availFromVirtual)
          else dataSpec.length
        } else {
          availFromVirtual
        }
      return remainingBytes
    }

    bdavMode = false
    transferInitializing(dataSpec)
    val len = upstream.open(dataSpec)
    openedUpstream = true
    transferStarted(dataSpec)
    return len
  }

  private fun detectBdavHeader(uri: Uri): Boolean {
    return runCatching {
      upstream.open(DataSpec.Builder().setUri(uri).setPosition(0L).setLength(576L).build())
      val probe = ByteArray(576)
      var total = 0
      while (total < probe.size) {
        val n = upstream.read(probe, total, probe.size - total)
        if (n == C.RESULT_END_OF_INPUT) break
        total += n
      }
      upstream.close()
      total >= 192 * 3 &&
        probe[0] != 0x47.toByte() &&
        probe[4] == 0x47.toByte() &&
        probe[192 + 4] == 0x47.toByte() &&
        probe[384 + 4] == 0x47.toByte()
    }.getOrDefault(false).also {
      runCatching { upstream.close() }
    }
  }

  override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
    if (!bdavMode) {
      val n = upstream.read(buffer, offset, length)
      if (n > 0) bytesTransferred(n)
      return n
    }
    if (length == 0) return 0
    if (remainingBytes == 0L) return C.RESULT_END_OF_INPUT

    val inPacket = (virtualPos % 188L).toInt()
    if (needSkip4 && inPacket == 0) {
      var skipped = 0
      while (skipped < 4) {
        val s = upstream.read(scratch4, skipped, 4 - skipped)
        if (s == C.RESULT_END_OF_INPUT) return C.RESULT_END_OF_INPUT
        skipped += s
      }
      needSkip4 = false
    }

    val maxByReq = if (remainingBytes != C.LENGTH_UNSET.toLong()) minOf(length.toLong(), remainingBytes).toInt() else length
    val toRead = minOf(maxByReq, 188 - inPacket).coerceAtLeast(1)
    val n = upstream.read(buffer, offset, toRead)
    if (n == C.RESULT_END_OF_INPUT) return C.RESULT_END_OF_INPUT

    virtualPos += n
    if (remainingBytes != C.LENGTH_UNSET.toLong()) {
      remainingBytes = (remainingBytes - n).coerceAtLeast(0L)
    }
    if ((virtualPos % 188L) == 0L) {
      needSkip4 = true
    }
    bytesTransferred(n)
    return n
  }

  override fun getUri(): Uri? = activeUri ?: upstream.uri

  override fun close() {
    activeUri = null
    bdavMode = false
    needSkip4 = false
    if (openedUpstream) {
      openedUpstream = false
      try {
        upstream.close()
      } finally {
        transferEnded()
      }
    }
  }
}

/**
 * Centralized, offline-first Media3 video engine for KronoFiles.
 * Handles broad container extraction, resilient track/decoder selection, ±10s seek math,
 * audio-only/video-only container state inspection, BDAV M2TS unwrapping, and external player MIME fallback.
 */
@OptIn(UnstableApi::class)
object KronoVideoEngine {

  val SUPPORTED_CONTAINER_PROFILES: List<VideoContainerProfile> =
    listOf(
      VideoContainerProfile("mp4", "video/mp4", VideoExtractorSupport.MEDIA3_NATIVE, "MPEG-4 Part 14"),
      VideoContainerProfile("m4v", "video/mp4", VideoExtractorSupport.MEDIA3_NATIVE, "iTunes MP4 Video"),
      VideoContainerProfile("mkv", "video/x-matroska", VideoExtractorSupport.MEDIA3_NATIVE, "Matroska Container"),
      VideoContainerProfile("avi", "video/x-msvideo", VideoExtractorSupport.MEDIA3_NATIVE, "Audio Video Interleave"),
      VideoContainerProfile("mov", "video/quicktime", VideoExtractorSupport.MEDIA3_NATIVE, "QuickTime Movie"),
      VideoContainerProfile("webm", "video/webm", VideoExtractorSupport.MEDIA3_NATIVE, "WebM / Matroska"),
      VideoContainerProfile("3gp", "video/3gpp", VideoExtractorSupport.MEDIA3_NATIVE, "3GPP Multimedia"),
      VideoContainerProfile("3g2", "video/3gpp", VideoExtractorSupport.MEDIA3_NATIVE, "3GPP2 Multimedia"),
      VideoContainerProfile("ts", "video/mp2t", VideoExtractorSupport.MEDIA3_NATIVE, "MPEG-2 Transport Stream"),
      VideoContainerProfile("m2ts", "video/mp2t", VideoExtractorSupport.MEDIA3_NATIVE, "Blu-ray BDAV MPEG-TS"),
      VideoContainerProfile("mts", "video/mp2t", VideoExtractorSupport.MEDIA3_NATIVE, "AVCHD MPEG-TS"),
      VideoContainerProfile("flv", "video/x-flv", VideoExtractorSupport.MEDIA3_NATIVE, "Flash Video"),
      VideoContainerProfile("f4v", "video/x-flv", VideoExtractorSupport.MEDIA3_NATIVE, "Flash MP4 Video"),
      VideoContainerProfile("ogv", "video/ogg", VideoExtractorSupport.MEDIA3_NATIVE, "Ogg Video"),
      VideoContainerProfile("mpg", "video/mpeg", VideoExtractorSupport.MEDIA3_NATIVE, "MPEG Program Stream"),
      VideoContainerProfile("mpeg", "video/mpeg", VideoExtractorSupport.MEDIA3_NATIVE, "MPEG Program Stream"),
      VideoContainerProfile("vob", "video/mpeg", VideoExtractorSupport.MEDIA3_NATIVE, "DVD Video Object"),
      VideoContainerProfile("wmv", "video/x-ms-wmv", VideoExtractorSupport.EXTERNAL_FALLBACK_REQUIRED, "Windows Media Video (ASF)"),
      VideoContainerProfile("asf", "video/x-ms-asf", VideoExtractorSupport.EXTERNAL_FALLBACK_REQUIRED, "Advanced Systems Format"),
      VideoContainerProfile("divx", "video/x-msvideo", VideoExtractorSupport.MEDIA3_NATIVE, "DivX AVI Container"),
      VideoContainerProfile("xvid", "video/x-msvideo", VideoExtractorSupport.MEDIA3_NATIVE, "Xvid AVI Container"),
      VideoContainerProfile("h264", "video/avc", VideoExtractorSupport.EXTERNAL_FALLBACK_REQUIRED, "Raw H.264 Annex-B Stream"),
      VideoContainerProfile("hevc", "video/hevc", VideoExtractorSupport.EXTERNAL_FALLBACK_REQUIRED, "Raw HEVC Annex-B Stream"),
    )

  fun profileForExtension(ext: String): VideoContainerProfile? {
    val normalized = ext.lowercase().trimStart('.')
    return SUPPORTED_CONTAINER_PROFILES.firstOrNull { it.extension == normalized }
  }

  fun createTrackSelector(context: Context): DefaultTrackSelector =
    DefaultTrackSelector(context).apply {
      parameters =
        DefaultTrackSelector.Parameters.Builder()
          .setExceedVideoConstraintsIfNecessary(true)
          .setExceedAudioConstraintsIfNecessary(true)
          .setExceedRendererCapabilitiesIfNecessary(true)
          .setAllowVideoMixedMimeTypeAdaptiveness(true)
          .setAllowAudioMixedMimeTypeAdaptiveness(true)
          .setAllowAudioMixedDecoderSupportAdaptiveness(true)
          .setAllowVideoNonSeamlessAdaptiveness(true)
          .setAllowMultipleAdaptiveSelections(true)
          .setAllowInvalidateSelectionsOnRendererCapabilitiesChange(true)
          .build()
    }

  fun createExtractorsFactory(): DefaultExtractorsFactory =
    DefaultExtractorsFactory()
      .setConstantBitrateSeekingEnabled(true)
      .setConstantBitrateSeekingAlwaysEnabled(true)
      .setAdtsExtractorFlags(AdtsExtractor.FLAG_ENABLE_CONSTANT_BITRATE_SEEKING)
      .setMp3ExtractorFlags(Mp3Extractor.FLAG_ENABLE_CONSTANT_BITRATE_SEEKING)
      .setTsExtractorFlags(
        DefaultTsPayloadReaderFactory.FLAG_ALLOW_NON_IDR_KEYFRAMES or
          DefaultTsPayloadReaderFactory.FLAG_DETECT_ACCESS_UNITS
      )

  fun createLoadControl(): DefaultLoadControl =
    DefaultLoadControl.Builder()
      .setBufferDurationsMs(12_000, 45_000, 1_500, 3_000)
      .setPrioritizeTimeOverSizeThresholds(true)
      .build()

  fun buildMediaItem(videoUri: Uri, fileNameOrPath: String? = null): MediaItem {
    val builder = MediaItem.Builder().setUri(videoUri)
    val ext = fileNameOrPath?.substringAfterLast('.', "")?.lowercase().orEmpty()
    val profile = profileForExtension(ext)
    if (profile != null && profile.extractorSupport == VideoExtractorSupport.MEDIA3_NATIVE) {
      when (profile.extension) {
        "mkv" -> builder.setMimeType(MimeTypes.VIDEO_MATROSKA)
        "webm" -> builder.setMimeType(MimeTypes.VIDEO_WEBM)
        "mp4", "m4v" -> builder.setMimeType(MimeTypes.VIDEO_MP4)
        "mov" -> builder.setMimeType("video/quicktime")
        "3gp", "3g2" -> builder.setMimeType(MimeTypes.VIDEO_H263)
        "flv", "f4v" -> builder.setMimeType(MimeTypes.VIDEO_FLV)
        "ts", "m2ts", "mts" -> builder.setMimeType(MimeTypes.VIDEO_MP2T)
        "avi", "divx", "xvid" -> builder.setMimeType(MimeTypes.VIDEO_AVI)
        "mpg", "mpeg", "vob" -> builder.setMimeType(MimeTypes.VIDEO_MPEG)
        "ogv" -> builder.setMimeType("video/ogg")
      }
    }
    return builder.build()
  }

  fun createExoPlayer(
    context: Context,
    videoUri: Uri,
    displayTitle: String? = null,
    trackSelector: DefaultTrackSelector = createTrackSelector(context),
  ): ExoPlayer {
    val renderersFactory =
      KronoAudioReactiveMeter.createRenderersFactory(
        context = context,
        channel = MediaReactiveChannel.VIDEO,
        preferExtensions = true,
      )
    val dataSourceFactory = BdavM2tsDataSource.Factory(DefaultDataSource.Factory(context))
    val extractorsFactory = createExtractorsFactory()
    val loadControl = createLoadControl()
    return ExoPlayer.Builder(context, renderersFactory)
      .setTrackSelector(trackSelector)
      .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory, extractorsFactory))
      .setLoadControl(loadControl)
      .setSeekParameters(SeekParameters.CLOSEST_SYNC)
      .setAudioAttributes(
        AudioAttributes.Builder()
          .setUsage(C.USAGE_MEDIA)
          .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
          .build(),
        /* handleAudioFocus = */ true,
      )
      .setHandleAudioBecomingNoisy(true)
      .build()
      .apply {
        setMediaItem(buildMediaItem(videoUri, displayTitle ?: videoUri.lastPathSegment))
        prepare()
        playWhenReady = true
      }
  }

  fun computeSeekTargetMs(
    currentPositionMs: Long,
    durationMs: Long,
    deltaMs: Long,
  ): Long {
    val safeCurrent = currentPositionMs.coerceAtLeast(0L)
    val safeDuration = durationMs.coerceAtLeast(0L)
    val raw = safeCurrent + deltaMs
    return if (safeDuration > 0L) raw.coerceIn(0L, safeDuration) else raw.coerceAtLeast(0L)
  }

  fun resolveExternalPlayerMime(videoPath: String, displayTitle: String): String {
    val fallbackExt = File(videoPath).extension
    val resolvedExt = displayTitle.substringAfterLast('.', fallbackExt).lowercase()
    return KronoStorageRepository.guessMimeType(resolvedExt)
      .takeIf { it.startsWith("video/") }
      ?: "video/*"
  }

  fun inspectTracksHealth(tracks: Tracks): VideoTracksHealth {
    val videoGroups = tracks.groups.filter { it.type == C.TRACK_TYPE_VIDEO }
    val audioGroups = tracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO }
    val textGroups = tracks.groups.filter { it.type == C.TRACK_TYPE_TEXT }

    val videoCount = videoGroups.sumOf { it.length }
    val audioCount = audioGroups.sumOf { it.length }
    val textCount = textGroups.sumOf { it.length }

    val hasSupportedVideo =
      videoGroups.any { g -> (0 until g.length).any { idx -> g.isTrackSupported(idx) } }
    val hasSupportedAudio =
      audioGroups.any { g -> (0 until g.length).any { idx -> g.isTrackSupported(idx) } }

    val unsupportedVideo = videoGroups.isNotEmpty() && !hasSupportedVideo
    val unsupportedAudio = audioGroups.isNotEmpty() && !hasSupportedAudio

    val vMime = videoGroups.firstOrNull()?.takeIf { it.length > 0 }?.getTrackFormat(0)?.sampleMimeType
    val aMime = audioGroups.firstOrNull()?.takeIf { it.length > 0 }?.getTrackFormat(0)?.sampleMimeType

    val detail =
      when {
        unsupportedVideo && unsupportedAudio ->
          "Video & audio codecs unsupported (${vMime ?: "video"} / ${aMime ?: "audio"})"
        unsupportedVideo ->
          "Video codec unsupported (${vMime ?: "codec"}) — audio only"
        unsupportedAudio ->
          "Audio codec unsupported (${aMime ?: "codec"}) — video only"
        else -> null
      }

    return VideoTracksHealth(
      hasVideoTracks = videoCount > 0,
      hasSupportedVideoTrack = hasSupportedVideo,
      hasAudioTracks = audioCount > 0,
      hasSupportedAudioTrack = hasSupportedAudio,
      hasSubtitleTracks = textCount > 0,
      videoTrackCount = videoCount,
      audioTrackCount = audioCount,
      subtitleTrackCount = textCount,
      primaryVideoMime = vMime,
      primaryAudioMime = aMime,
      unsupportedDetail = detail,
    )
  }

  fun classifyPlaybackOutcome(
    playbackError: String?,
    tracksHealth: VideoTracksHealth,
    probeResult: Media3ProbeResult? = null,
  ): VideoMatrixStatus {
    if (!playbackError.isNullOrBlank()) return VideoMatrixStatus.FALLBACK
    if (tracksHealth.shouldOfferExternalFallback) return VideoMatrixStatus.FALLBACK
    if (probeResult != null && probeResult.status != VideoMatrixStatus.PASS) return probeResult.status
    return VideoMatrixStatus.PASS
  }

  /**
   * Lists decoders exposed by Android MediaCodecList on the current device/runtime.
   */
  fun queryDeviceSupportedCodecMimes(): Set<String> =
    runCatching {
      MediaCodecList(MediaCodecList.ALL_CODECS).codecInfos
        .asSequence()
        .filter { !it.isEncoder }
        .flatMap { it.supportedTypes.asSequence() }
        .map { it.lowercase() }
        .toSet()
    }.getOrDefault(emptySet())

  /**
   * Runs a real byte-level Media3 container sniff + extraction pass against [file] using
   * KronoFiles' production [createExtractorsFactory] (and a BDAV 192->188 adapter if needed for .m2ts).
   */
  fun probeFileWithMedia3(file: File): Media3ProbeResult {
    val ext = file.extension.lowercase()
    val mime = KronoStorageRepository.guessMimeType(ext)
    if (!file.exists() || file.length() <= 0L) {
      return Media3ProbeResult(
        fileName = file.name,
        extension = ext,
        mimeType = mime,
        errorMessage = "Test clip does not exist or is empty",
        status = VideoMatrixStatus.FAIL,
        notes = "Missing/empty media file",
      )
    }

    val uri = Uri.fromFile(file)
    val factory = createExtractorsFactory()
    val candidateExtractors = factory.createExtractors(uri, emptyMap())

    val dataSource = BdavM2tsDataSource(FileDataSource())
    try {
      val openedLength = dataSource.open(DataSpec(uri))
      val length = if (openedLength != C.LENGTH_UNSET.toLong()) openedLength else file.length()
      var matchedExtractor: Extractor? = null

      for (extractor in candidateExtractors) {
        dataSource.close()
        dataSource.open(DataSpec(uri))
        val sniffInput = DefaultExtractorInput(dataSource, 0L, length)
        val sniffed = runCatching { extractor.sniff(sniffInput) }.getOrDefault(false)
        if (sniffed) {
          matchedExtractor = extractor
          break
        }
      }

      if (matchedExtractor == null) {
        candidateExtractors.forEach { runCatching { it.release() } }
        val profile = profileForExtension(ext)
        return if (profile?.extractorSupport == VideoExtractorSupport.EXTERNAL_FALLBACK_REQUIRED) {
          Media3ProbeResult(
            fileName = file.name,
            extension = ext,
            mimeType = mime,
            extractorName = null,
            errorMessage = "Media3 has no built-in extractor for .$ext (${profile.description}); routed to External Player",
            status = VideoMatrixStatus.FALLBACK,
            notes = "Clean external fallback for .$ext",
          )
        } else {
          Media3ProbeResult(
            fileName = file.name,
            extension = ext,
            mimeType = mime,
            extractorName = null,
            errorMessage = "No Media3 extractor matched .$ext header",
            status = VideoMatrixStatus.FAIL,
            notes = "Extractor sniff failed",
          )
        }
      }

      dataSource.close()
      dataSource.open(DataSpec(uri))
      val extractorTitle =
        if (ext in setOf("m2ts", "mts") && file.length() != length) {
          "${matchedExtractor::class.java.simpleName} (BdavM2ts)"
        } else {
          matchedExtractor::class.java.simpleName
        }
      return runExtractorReadPass(
        extractor = matchedExtractor,
        input = DefaultExtractorInput(dataSource, 0L, length),
        dataSource = dataSource,
        uri = uri,
        length = length,
        fileName = file.name,
        ext = ext,
        mime = mime,
        extractorLabel = extractorTitle,
      ).also {
        candidateExtractors.forEach { runCatching { it.release() } }
      }
    } catch (t: Throwable) {
      candidateExtractors.forEach { runCatching { it.release() } }
      return Media3ProbeResult(
        fileName = file.name,
        extension = ext,
        mimeType = mime,
        errorMessage = t.message ?: t::class.java.simpleName,
        status = VideoMatrixStatus.FAIL,
        notes = "Probe threw exception: ${t::class.java.simpleName}",
      )
    } finally {
      runCatching { dataSource.close() }
    }
  }

  private fun runExtractorReadPass(
    extractor: Extractor,
    input: ExtractorInput,
    dataSource: DataSource,
    uri: Uri,
    length: Long,
    fileName: String,
    ext: String,
    mime: String,
    extractorLabel: String,
  ): Media3ProbeResult {
    val output = RecordingExtractorOutput()
    extractor.init(output)

    var currentInput = input
    val posHolder = PositionHolder()
    var steps = 0
    var readError: String? = null

    while (steps < 512) {
      steps++
      val res =
        try {
          extractor.read(currentInput, posHolder)
        } catch (_: EOFException) {
          Extractor.RESULT_END_OF_INPUT
        } catch (t: Throwable) {
          readError = t.message ?: t::class.java.simpleName
          break
        }
      if (res == Extractor.RESULT_END_OF_INPUT) break
      if (res == Extractor.RESULT_SEEK) {
        val nextPos = posHolder.position
        dataSource.close()
        dataSource.open(DataSpec.Builder().setUri(uri).setPosition(nextPos).build())
        currentInput = DefaultExtractorInput(dataSource, nextPos, length)
      }
      if (output.endedTracks && output.samplesRead >= 8) break
    }

    val videoMimes = output.videoFormats.mapNotNull { it.sampleMimeType }
    val audioMimes = output.audioFormats.mapNotNull { it.sampleMimeType }
    val textMimes = output.textFormats.mapNotNull { it.sampleMimeType }
    val totalTracks = output.videoFormats.size + output.audioFormats.size + output.textFormats.size
    val status =
      when {
        readError != null -> VideoMatrixStatus.FAIL
        totalTracks == 0 -> VideoMatrixStatus.FAIL
        else -> VideoMatrixStatus.PASS
      }

    return Media3ProbeResult(
      fileName = fileName,
      extension = ext,
      mimeType = mime,
      extractorName = extractorLabel,
      trackCount = totalTracks,
      videoMimes = videoMimes,
      audioMimes = audioMimes,
      textMimes = textMimes,
      isSeekable = output.seekMap?.isSeekable ?: false,
      durationUs = output.seekMap?.durationUs ?: C.TIME_UNSET,
      samplesRead = output.samplesRead,
      errorMessage = readError,
      status = status,
      notes =
        if (status == VideoMatrixStatus.PASS) {
          "Extracted $totalTracks track(s) via $extractorLabel"
        } else {
          readError ?: "0 tracks parsed"
        },
    )
  }

  private class RecordingExtractorOutput : ExtractorOutput {
    val videoFormats = mutableListOf<Format>()
    val audioFormats = mutableListOf<Format>()
    val textFormats = mutableListOf<Format>()
    var endedTracks = false
    var seekMap: SeekMap? = null
    var samplesRead = 0

    override fun track(id: Int, type: Int): TrackOutput {
      return object : TrackOutput {
        override fun format(format: Format) {
          when {
            type == C.TRACK_TYPE_VIDEO || format.sampleMimeType?.startsWith("video/") == true ->
              videoFormats.add(format)
            type == C.TRACK_TYPE_AUDIO || format.sampleMimeType?.startsWith("audio/") == true ->
              audioFormats.add(format)
            type == C.TRACK_TYPE_TEXT ||
              format.sampleMimeType?.startsWith("text/") == true ||
              format.sampleMimeType?.startsWith("application/") == true ->
              textFormats.add(format)
          }
        }

        override fun sampleData(
          input: androidx.media3.common.DataReader,
          length: Int,
          allowEndOfInput: Boolean,
          sampleDataPart: Int,
        ): Int {
          val sink = ByteArray(length.coerceAtMost(8192))
          var remaining = length
          while (remaining > 0) {
            val read = input.read(sink, 0, minOf(remaining, sink.size))
            if (read == C.RESULT_END_OF_INPUT) {
              if (allowEndOfInput) return C.RESULT_END_OF_INPUT
              throw EOFException()
            }
            remaining -= read
          }
          return length
        }

        override fun sampleData(data: ParsableByteArray, length: Int, sampleDataPart: Int) {
          data.skipBytes(length)
        }

        override fun sampleMetadata(
          timeUs: Long,
          flags: Int,
          size: Int,
          offset: Int,
          cryptoData: TrackOutput.CryptoData?,
        ) {
          samplesRead++
        }
      }
    }

    override fun endTracks() {
      endedTracks = true
    }

    override fun seekMap(seekMap: SeekMap) {
      this.seekMap = seekMap
    }
  }
}
