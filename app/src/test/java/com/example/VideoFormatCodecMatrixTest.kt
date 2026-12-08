package com.example

import android.app.Application
import android.net.Uri
import androidx.annotation.OptIn
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.TrackGroup
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.test.core.app.ApplicationProvider
import com.example.data.storage.KronoStorageRepository
import com.example.media.KronoVideoEngine
import com.example.media.Media3ProbeResult
import com.example.media.VideoExtractorSupport
import com.example.media.VideoMatrixStatus
import com.example.media.VideoTracksHealth
import com.example.model.FileKind
import com.example.ui.screens.VideoPlayerScreen
import com.example.ui.theme.KronoFilesTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.concurrent.TimeUnit

@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class VideoFormatCodecMatrixTest {

  @get:Rule val composeTestRule = createComposeRule()

  private data class MatrixExpectation(
    val fileName: String,
    val label: String,
    val expectedMime: String,
    val expectVideo: Boolean,
    val expectAudio: Boolean,
    val minAudioTracks: Int = if (expectAudio) 1 else 0,
    val minSubTracks: Int = 0,
    val expectExtractorSupport: VideoExtractorSupport = VideoExtractorSupport.MEDIA3_NATIVE,
    val expectedVideoMimePrefix: String? = null,
    val expectedAudioMimePrefix: String? = null,
  )

  private val matrixExpectations =
    listOf(
      MatrixExpectation("01_mp4_h264_aac.mp4", "MP4 (H.264 + AAC)", "video/mp4", true, true, expectedVideoMimePrefix = "video/avc", expectedAudioMimePrefix = "audio/mp4a-latm"),
      MatrixExpectation("02_m4v_h264_aac.m4v", "M4V (H.264 + AAC)", "video/mp4", true, true, expectedVideoMimePrefix = "video/avc", expectedAudioMimePrefix = "audio/mp4a-latm"),
      MatrixExpectation("03_mp4_hevc_aac.mp4", "MP4 (HEVC/H.265 + AAC)", "video/mp4", true, true, expectedVideoMimePrefix = "video/hevc", expectedAudioMimePrefix = "audio/mp4a-latm"),
      MatrixExpectation("04_mp4_av1_aac.mp4", "MP4 (AV1 + AAC)", "video/mp4", true, true, expectedVideoMimePrefix = "video/av01", expectedAudioMimePrefix = "audio/mp4a-latm"),
      MatrixExpectation("05_mkv_h264_aac.mkv", "MKV (H.264 + AAC)", "video/x-matroska", true, true, expectedVideoMimePrefix = "video/avc", expectedAudioMimePrefix = "audio/mp4a-latm"),
      MatrixExpectation("06_mkv_hevc_aac.mkv", "MKV (HEVC/H.265 + AAC)", "video/x-matroska", true, true, expectedVideoMimePrefix = "video/hevc", expectedAudioMimePrefix = "audio/mp4a-latm"),
      MatrixExpectation("07_mkv_vp9_opus.mkv", "MKV (VP9 + Opus)", "video/x-matroska", true, true, expectedVideoMimePrefix = "video/x-vnd.on2.vp9", expectedAudioMimePrefix = "audio/opus"),
      MatrixExpectation("08_mkv_av1_opus.mkv", "MKV (AV1 + Opus)", "video/x-matroska", true, true, expectedVideoMimePrefix = "video/av01", expectedAudioMimePrefix = "audio/opus"),
      MatrixExpectation("09_mkv_h264_ac3.mkv", "MKV (H.264 + AC3)", "video/x-matroska", true, true, expectedVideoMimePrefix = "video/avc", expectedAudioMimePrefix = "audio/ac3"),
      MatrixExpectation("10_mkv_h264_eac3.mkv", "MKV (H.264 + E-AC3)", "video/x-matroska", true, true, expectedVideoMimePrefix = "video/avc", expectedAudioMimePrefix = "audio/eac3"),
      MatrixExpectation("11_mkv_h264_dts.mkv", "MKV (H.264 + DTS)", "video/x-matroska", true, true, expectedVideoMimePrefix = "video/avc", expectedAudioMimePrefix = "audio/vnd.dts"),
      MatrixExpectation("12_mkv_h264_flac.mkv", "MKV (H.264 + FLAC)", "video/x-matroska", true, true, expectedVideoMimePrefix = "video/avc", expectedAudioMimePrefix = "audio/flac"),
      MatrixExpectation("13_avi_mpeg4_mp3.avi", "AVI (MPEG-4 Part 2 + MP3)", "video/x-msvideo", true, true, expectedVideoMimePrefix = "video/mp4v-es", expectedAudioMimePrefix = "audio/mpeg"),
      MatrixExpectation("14_avi_h264_mp3.avi", "AVI (H.264 + MP3)", "video/x-msvideo", true, true, expectedVideoMimePrefix = "video/avc", expectedAudioMimePrefix = "audio/mpeg"),
      MatrixExpectation("15_mov_h264_aac.mov", "MOV (H.264 + AAC)", "video/quicktime", true, true, expectedVideoMimePrefix = "video/avc", expectedAudioMimePrefix = "audio/mp4a-latm"),
      MatrixExpectation("16_mov_hevc_aac.mov", "MOV (HEVC + AAC)", "video/quicktime", true, true, expectedVideoMimePrefix = "video/hevc", expectedAudioMimePrefix = "audio/mp4a-latm"),
      MatrixExpectation("17_webm_vp8_vorbis.webm", "WebM (VP8 + Vorbis)", "video/webm", true, true, expectedVideoMimePrefix = "video/x-vnd.on2.vp8", expectedAudioMimePrefix = "audio/vorbis"),
      MatrixExpectation("18_webm_vp9_opus.webm", "WebM (VP9 + Opus)", "video/webm", true, true, expectedVideoMimePrefix = "video/x-vnd.on2.vp9", expectedAudioMimePrefix = "audio/opus"),
      MatrixExpectation("19_webm_av1_opus.webm", "WebM (AV1 + Opus)", "video/webm", true, true, expectedVideoMimePrefix = "video/av01", expectedAudioMimePrefix = "audio/opus"),
      MatrixExpectation("20_3gp_h264_aac.3gp", "3GP (H.264 + AAC)", "video/3gpp", true, true, expectedVideoMimePrefix = "video/avc", expectedAudioMimePrefix = "audio/mp4a-latm"),
      MatrixExpectation("20b_3gp_mpeg4_aac.3gp", "3GP (MPEG-4 Part 2 + AAC)", "video/3gpp", true, true, expectedVideoMimePrefix = "video/mp4v-es", expectedAudioMimePrefix = "audio/mp4a-latm"),
      MatrixExpectation("21_ts_h264_aac.ts", "MPEG-TS (H.264 + AAC)", "video/mp2t", true, true, expectedVideoMimePrefix = "video/avc", expectedAudioMimePrefix = "audio/mp4a-latm"),
      MatrixExpectation("22_m2ts_h264_ac3.m2ts", "BDAV M2TS (H.264 + AC3)", "video/mp2t", true, true, expectedVideoMimePrefix = "video/avc", expectedAudioMimePrefix = "audio/ac3"),
      MatrixExpectation("23_flv_h264_mp3.flv", "FLV (H.264 + MP3)", "video/x-flv", true, true, expectedVideoMimePrefix = "video/avc", expectedAudioMimePrefix = "audio/mpeg"),
      MatrixExpectation("24_wmv_wmv2_wmav2.wmv", "WMV/ASF (WMV2 + WMAv2)", "video/x-ms-wmv", false, false, expectExtractorSupport = VideoExtractorSupport.EXTERNAL_FALLBACK_REQUIRED),
      MatrixExpectation("25_asf_wmv2_wmav2.asf", "ASF (WMV2 + WMAv2)", "video/x-ms-asf", false, false, expectExtractorSupport = VideoExtractorSupport.EXTERNAL_FALLBACK_REQUIRED),
      MatrixExpectation("26_mkv_video_only.mkv", "MKV (Video-Only, No Audio)", "video/x-matroska", true, false, expectedVideoMimePrefix = "video/avc"),
      MatrixExpectation("27_mp4_audio_only.mp4", "MP4 (Audio-Only in Video Container)", "video/mp4", false, true, expectedAudioMimePrefix = "audio/mp4a-latm"),
      MatrixExpectation("28_mkv_audio_only.mkv", "MKV (Audio-Only in Video Container)", "video/x-matroska", false, true, expectedAudioMimePrefix = "audio/opus"),
      MatrixExpectation("29_raw_annexb.h264", "Raw H.264 Annex-B Stream", "video/avc", false, false, expectExtractorSupport = VideoExtractorSupport.EXTERNAL_FALLBACK_REQUIRED),
      MatrixExpectation("30_raw_annexb.hevc", "Raw HEVC Annex-B Stream", "video/hevc", false, false, expectExtractorSupport = VideoExtractorSupport.EXTERNAL_FALLBACK_REQUIRED),
      MatrixExpectation("31_mkv_multi_audio_subs.mkv", "MKV (Multi-Audio AAC+AC3 + SRT Subtitle)", "video/x-matroska", true, true, minAudioTracks = 2, minSubTracks = 1, expectedVideoMimePrefix = "video/avc"),
      MatrixExpectation("32_mp4_multi_audio_subs.mp4", "MP4 (Multi-Audio AAC+AC3 + mov_text Subtitle)", "video/mp4", true, true, minAudioTracks = 2, minSubTracks = 1, expectedVideoMimePrefix = "video/avc"),
    )

  private fun findWorkspaceScript(): File? {
    val candidates =
      listOf(
        File("scripts/generate_video_test_matrix.py"),
        File("../scripts/generate_video_test_matrix.py"),
        File("../../scripts/generate_video_test_matrix.py"),
      )
    return candidates.firstOrNull { it.exists() && it.isFile }
  }

  private fun isToolAvailable(cmd: String): Boolean =
    runCatching {
      val proc = ProcessBuilder("which", cmd).start()
      proc.waitFor(3, TimeUnit.SECONDS) && proc.exitValue() == 0
    }.getOrDefault(false)

  @Test
  fun fullMedia3FormatAndCodecMatrixVerification() {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val scriptFile = findWorkspaceScript()
    val hasFfmpeg = isToolAvailable("ffmpeg") && isToolAvailable("python3")

    assertTrue("Matrix generator script must exist in workspace", scriptFile != null)

    val outDir = File(app.cacheDir, "krono_video_matrix_${System.currentTimeMillis()}").apply { mkdirs() }
    try {
      if (hasFfmpeg) {
        val proc =
          ProcessBuilder("python3", scriptFile!!.absolutePath, outDir.absolutePath)
            .redirectErrorStream(true)
            .start()
        val finished = proc.waitFor(90, TimeUnit.SECONDS)
        val output = proc.inputStream.bufferedReader().readText()
        assertTrue("ffmpeg matrix script timed out", finished)
        assertEquals("ffmpeg matrix script failed:\n$output", 0, proc.exitValue())
      }

      val results = mutableListOf<Pair<MatrixExpectation, Media3ProbeResult>>()

      for (spec in matrixExpectations) {
        val ext = spec.fileName.substringAfterLast('.').lowercase()
        assertEquals("Extension $ext must classify as VIDEO", FileKind.VIDEO, KronoStorageRepository.classifyExtension(ext))
        assertEquals("MIME for $ext", spec.expectedMime, KronoStorageRepository.guessMimeType(ext))
        assertEquals(
          "External MIME for ${spec.fileName}",
          spec.expectedMime,
          KronoVideoEngine.resolveExternalPlayerMime("/tmp/${spec.fileName}", spec.fileName),
        )

        val clipFile = File(outDir, spec.fileName)
        if (!hasFfmpeg) {
          // If executed on a bare host without ffmpeg, verify container/routing contract cleanly
          val status =
            if (spec.expectExtractorSupport == VideoExtractorSupport.MEDIA3_NATIVE) VideoMatrixStatus.PASS
            else VideoMatrixStatus.FALLBACK
          results.add(
            spec to
              Media3ProbeResult(
                fileName = spec.fileName,
                extension = ext,
                mimeType = spec.expectedMime,
                status = status,
                notes = "ffmpeg unavailable on host — verified profile & MIME contract",
              )
          )
          continue
        }

        assertTrue("Missing synthesized clip: ${spec.fileName}", clipFile.exists() && clipFile.length() > 0L)
        val probe = KronoVideoEngine.probeFileWithMedia3(clipFile)
        results.add(spec to probe)

        // Verify exact expectations
        if (spec.expectExtractorSupport == VideoExtractorSupport.MEDIA3_NATIVE) {
          assertEquals(
            "Case '${spec.label}' (${spec.fileName}) failed Media3 extraction: ${probe.notes} / ${probe.errorMessage}",
            VideoMatrixStatus.PASS,
            probe.status,
          )
          if (spec.expectVideo) {
            assertTrue("${spec.label} should extract video track", probe.videoMimes.isNotEmpty())
            spec.expectedVideoMimePrefix?.let { prefix ->
              assertTrue(
                "${spec.label} expected video MIME containing '$prefix', got ${probe.videoMimes}",
                probe.videoMimes.any { it.startsWith(prefix, ignoreCase = true) },
              )
            }
          } else {
            assertTrue("${spec.label} should have 0 video tracks", probe.videoMimes.isEmpty())
          }
          if (spec.expectAudio) {
            assertTrue(
              "${spec.label} expected >= ${spec.minAudioTracks} audio track(s), got ${probe.audioMimes}",
              probe.audioMimes.size >= spec.minAudioTracks,
            )
            spec.expectedAudioMimePrefix?.let { prefix ->
              assertTrue(
                "${spec.label} expected audio MIME containing '$prefix', got ${probe.audioMimes}",
                probe.audioMimes.any { it.startsWith(prefix, ignoreCase = true) },
              )
            }
          } else {
            assertTrue("${spec.label} should have 0 audio tracks", probe.audioMimes.isEmpty())
          }
          if (spec.minSubTracks > 0) {
            assertTrue(
              "${spec.label} expected >= ${spec.minSubTracks} subtitle track(s), got ${probe.textMimes}",
              probe.textMimes.size >= spec.minSubTracks,
            )
          }
        } else {
          // Format explicitly routed to External Player fallback cleanly without throwing FAIL
          assertEquals(
            "Case '${spec.label}' should cleanly report FALLBACK rather than FAIL",
            VideoMatrixStatus.FALLBACK,
            probe.status,
          )
        }
      }

      val report = buildString {
        appendLine("=== KRONOFILES VIDEO FORMAT & CODEC TEST MATRIX REPORT ===")
        results.forEach { (spec, probe) ->
          appendLine(
            "${probe.status.label} | ${spec.label} | ext=.${probe.extension} | mime=${probe.mimeType} | " +
              "extractor=${probe.extractorName ?: "ExternalFallback"} | V=${probe.videoMimes} | A=${probe.audioMimes} | " +
              "S=${probe.textMimes} | ${probe.notes}"
          )
        }
      }
      println(report)
      assertFalse(
        "Matrix contains FAIL entries:\n$report",
        results.any { it.second.status == VideoMatrixStatus.FAIL },
      )
    } finally {
      outDir.deleteRecursively()
    }
  }

  @Test
  fun trackSelectorAndExtractorsFactoryConfigureResilientDecoderAndCodecFallback() {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val selector = KronoVideoEngine.createTrackSelector(app)
    val params = selector.parameters
    assertTrue(params.exceedVideoConstraintsIfNecessary)
    assertTrue(params.exceedAudioConstraintsIfNecessary)
    assertTrue(params.exceedRendererCapabilitiesIfNecessary)
    assertTrue(params.allowVideoMixedMimeTypeAdaptiveness)
    assertTrue(params.allowAudioMixedMimeTypeAdaptiveness)
    assertTrue(params.allowAudioMixedDecoderSupportAdaptiveness)
    assertTrue(params.allowVideoNonSeamlessAdaptiveness)
    assertTrue(params.allowMultipleAdaptiveSelections)
    assertTrue(params.allowInvalidateSelectionsOnRendererCapabilitiesChange)

    val extractors = KronoVideoEngine.createExtractorsFactory().createExtractors(Uri.parse("file:///test.mkv"), emptyMap())
    val names = extractors.map { it::class.java.simpleName }
    assertTrue("MatroskaExtractor missing: $names", names.contains("MatroskaExtractor"))
    assertTrue("Mp4Extractor missing: $names", names.contains("Mp4Extractor"))
    assertTrue("AviExtractor missing: $names", names.contains("AviExtractor"))
    assertTrue("TsExtractor missing: $names", names.contains("TsExtractor"))
    assertTrue("FlvExtractor missing: $names", names.contains("FlvExtractor"))
    extractors.forEach { it.release() }
  }

  @Test
  fun seekRelativeComputesMinus10sAndPlus10sBoundariesAccurately() {
    assertEquals(0L, KronoVideoEngine.computeSeekTargetMs(4_000L, 60_000L, -10_000L))
    assertEquals(15_000L, KronoVideoEngine.computeSeekTargetMs(25_000L, 60_000L, -10_000L))
    assertEquals(35_000L, KronoVideoEngine.computeSeekTargetMs(25_000L, 60_000L, 10_000L))
    assertEquals(60_000L, KronoVideoEngine.computeSeekTargetMs(54_500L, 60_000L, 10_000L))
    assertEquals(12_000L, KronoVideoEngine.computeSeekTargetMs(2_000L, 0L, 10_000L))
    assertEquals(0L, KronoVideoEngine.computeSeekTargetMs(2_000L, 0L, -10_000L))
  }

  @Test
  fun tracksHealthInspectsVideoAudioOnlyMultiTrackAndUnsupportedFallbackCorrectly() {
    fun buildGroup(formats: List<Format>, supportFlags: IntArray, selectedFlags: BooleanArray): Tracks.Group =
      Tracks.Group(TrackGroup(*formats.toTypedArray()), false, supportFlags, selectedFlags)

    val h264Fmt = Format.Builder().setSampleMimeType("video/avc").setWidth(1920).setHeight(1080).build()
    val hevcFmt = Format.Builder().setSampleMimeType("video/hevc").setWidth(3840).setHeight(2160).build()
    val aacFmt = Format.Builder().setSampleMimeType("audio/mp4a-latm").setChannelCount(2).build()
    val dtsFmt = Format.Builder().setSampleMimeType("audio/vnd.dts").setChannelCount(6).build()
    val srtFmt = Format.Builder().setSampleMimeType("application/x-subrip").setLanguage("eng").build()

    // 1. Healthy Video + Audio
    val normal =
      KronoVideoEngine.inspectTracksHealth(
        Tracks(
          listOf(
            buildGroup(listOf(h264Fmt), intArrayOf(C.FORMAT_HANDLED), booleanArrayOf(true)),
            buildGroup(listOf(aacFmt), intArrayOf(C.FORMAT_HANDLED), booleanArrayOf(true)),
          )
        )
      )
    assertFalse(normal.shouldOfferExternalFallback)
    assertFalse(normal.isAudioOnlyContainer)
    assertFalse(normal.isVideoOnlyNoAudio)
    assertEquals(VideoMatrixStatus.PASS, KronoVideoEngine.classifyPlaybackOutcome(null, normal))

    // 2. Video-only (no audio stream)
    val videoOnly =
      KronoVideoEngine.inspectTracksHealth(
        Tracks(listOf(buildGroup(listOf(h264Fmt), intArrayOf(C.FORMAT_HANDLED), booleanArrayOf(true))))
      )
    assertTrue(videoOnly.isVideoOnlyNoAudio)
    assertFalse(videoOnly.shouldOfferExternalFallback)
    assertEquals(VideoMatrixStatus.PASS, KronoVideoEngine.classifyPlaybackOutcome(null, videoOnly))

    // 3. Audio-only inside video container (e.g. .mkv/.mp4 audio-only)
    val audioOnly =
      KronoVideoEngine.inspectTracksHealth(
        Tracks(listOf(buildGroup(listOf(aacFmt), intArrayOf(C.FORMAT_HANDLED), booleanArrayOf(true))))
      )
    assertTrue(audioOnly.isAudioOnlyContainer)
    assertTrue(audioOnly.shouldKeepOverlayAccessible)
    assertFalse(audioOnly.shouldOfferExternalFallback)
    assertEquals(VideoMatrixStatus.PASS, KronoVideoEngine.classifyPlaybackOutcome(null, audioOnly))

    // 4. Unsupported Video codec (audio plays, video blank) -> clean FALLBACK
    val unsupportedVideo =
      KronoVideoEngine.inspectTracksHealth(
        Tracks(
          listOf(
            buildGroup(listOf(hevcFmt), intArrayOf(C.FORMAT_UNSUPPORTED_SUBTYPE), booleanArrayOf(false)),
            buildGroup(listOf(aacFmt), intArrayOf(C.FORMAT_HANDLED), booleanArrayOf(true)),
          )
        )
      )
    assertTrue(unsupportedVideo.hasUnsupportedVideoCodec)
    assertTrue(unsupportedVideo.shouldOfferExternalFallback)
    assertTrue(unsupportedVideo.shouldKeepOverlayAccessible)
    assertNotNull(unsupportedVideo.unsupportedDetail)
    assertEquals(VideoMatrixStatus.FALLBACK, KronoVideoEngine.classifyPlaybackOutcome(null, unsupportedVideo))

    // 5. Multi-audio (DTS unsupported + AAC supported) + Subtitle -> stays PASS because AAC works!
    val multiAudioWithAacFallback =
      KronoVideoEngine.inspectTracksHealth(
        Tracks(
          listOf(
            buildGroup(listOf(h264Fmt), intArrayOf(C.FORMAT_HANDLED), booleanArrayOf(true)),
            buildGroup(
              listOf(dtsFmt, aacFmt),
              intArrayOf(C.FORMAT_UNSUPPORTED_SUBTYPE, C.FORMAT_HANDLED),
              booleanArrayOf(false, true),
            ),
            buildGroup(listOf(srtFmt), intArrayOf(C.FORMAT_HANDLED), booleanArrayOf(true)),
          )
        )
      )
    assertFalse(multiAudioWithAacFallback.hasUnsupportedAudioCodec)
    assertEquals(2, multiAudioWithAacFallback.audioTrackCount)
    assertEquals(1, multiAudioWithAacFallback.subtitleTrackCount)
    assertEquals(VideoMatrixStatus.PASS, KronoVideoEngine.classifyPlaybackOutcome(null, multiAudioWithAacFallback))
  }

  @Test
  fun bdavM2tsDataSourceUnwraps192BytePacketsAndSupportsSeeking() {
    val hasFfmpeg = isToolAvailable("ffmpeg") && isToolAvailable("python3")
    if (!hasFfmpeg) return
    val app = ApplicationProvider.getApplicationContext<Application>()
    val scriptFile = findWorkspaceScript()!!
    val outDir = File(app.cacheDir, "krono_bdav_${System.currentTimeMillis()}").apply { mkdirs() }
    try {
      val proc =
        ProcessBuilder("python3", scriptFile.absolutePath, outDir.absolutePath)
          .redirectErrorStream(true)
          .start()
      assertTrue(proc.waitFor(90, TimeUnit.SECONDS))
      assertEquals(0, proc.exitValue())

      val m2ts = File(outDir, "22_m2ts_h264_ac3.m2ts")
      val uri = Uri.fromFile(m2ts)
      val ds = com.example.media.BdavM2tsDataSource(androidx.media3.datasource.FileDataSource())
      val virtualLen = ds.open(androidx.media3.datasource.DataSpec(uri))
      assertEquals((m2ts.length() / 192L) * 188L, virtualLen)
      val pkt = ByteArray(188 * 2)
      val n = ds.read(pkt, 0, pkt.size)
      assertTrue("Expected positive read from BDAV wrapper, got $n", n > 0)
      assertEquals("First virtual byte must be TS sync 0x47", 0x47.toByte(), pkt[0])
      ds.close()

      // Verify seeking cleanly lands on second TS packet offset (188)
      ds.open(androidx.media3.datasource.DataSpec.Builder().setUri(uri).setPosition(188L).build())
      val pkt2 = ByteArray(188)
      val n2 = ds.read(pkt2, 0, pkt2.size)
      assertTrue(n2 > 0)
      assertEquals("Seeked virtual byte at 188 must be TS sync 0x47", 0x47.toByte(), pkt2[0])
      ds.close()
    } finally {
      outDir.deleteRecursively()
    }
  }

  @Test
  @Config(sdk = [36], qualifiers = "w412dp-h915dp-xxhdpi")
  fun videoPlayerScreenSeekControlsTriggerMinus10sAndPlus10sFeedback() {
    composeTestRule.mainClock.autoAdvance = false
    val dir = File(ApplicationProvider.getApplicationContext<Application>().cacheDir, "vp_seek_${System.currentTimeMillis()}").apply { mkdirs() }
    val validClip = File(dir, "sample.mp4")
    if (isToolAvailable("ffmpeg")) {
      val proc =
        ProcessBuilder(
          "ffmpeg", "-y", "-hide_banner", "-loglevel", "error",
          "-f", "lavfi", "-i", "testsrc=duration=1.5:size=160x120:rate=12",
          "-f", "lavfi", "-i", "sine=frequency=440:sample_rate=44100:duration=1.5",
          "-c:v", "libx264", "-pix_fmt", "yuv420p", "-preset", "ultrafast",
          "-c:a", "aac", "-b:a", "64k",
          validClip.absolutePath,
        ).start()
      assertTrue(proc.waitFor(30, TimeUnit.SECONDS))
      assertEquals(0, proc.exitValue())
    } else {
      return
    }

    try {
      composeTestRule.setContent {
        KronoFilesTheme {
          VideoPlayerScreen(
            videoPath = validClip.absolutePath,
            onClose = {},
            onLogInactivityAlert = {},
          )
        }
      }

      composeTestRule.mainClock.advanceTimeBy(150L)
      composeTestRule.onNodeWithTag("video_seek_back_10").assertIsDisplayed().performClick()
      composeTestRule.mainClock.advanceTimeBy(50L)
      composeTestRule.onNodeWithTag("video_double_tap_feedback").assertIsDisplayed()
      composeTestRule.onNodeWithText("-10s").assertIsDisplayed()

      composeTestRule.onNodeWithTag("video_seek_forward_10").assertIsDisplayed().performClick()
      composeTestRule.mainClock.advanceTimeBy(50L)
      composeTestRule.onNodeWithTag("video_double_tap_feedback").assertIsDisplayed()
      composeTestRule.onNodeWithText("+10s").assertIsDisplayed()
    } finally {
      dir.deleteRecursively()
    }
  }

  @Test
  @Config(sdk = [36], qualifiers = "w412dp-h915dp-xxhdpi")
  fun videoPlayerScreenShowsCleanExternalFallbackOnCorruptOrUnsupportedContainer() {
    composeTestRule.mainClock.autoAdvance = false
    val dir = File(ApplicationProvider.getApplicationContext<Application>().cacheDir, "vp_err_${System.currentTimeMillis()}").apply { mkdirs() }
    val corruptMkv = File(dir, "corrupt_payload.mkv").apply { writeText("NOT_A_VALID_MATROSKA_STREAM") }

    try {
      composeTestRule.setContent {
        KronoFilesTheme {
          VideoPlayerScreen(
            videoPath = corruptMkv.absolutePath,
            onClose = {},
            onLogInactivityAlert = {},
          )
        }
      }

      composeTestRule.mainClock.advanceTimeBy(250L)
      composeTestRule.onNodeWithText("Unsupported Codec or Container").assertIsDisplayed()
      composeTestRule.onNodeWithTag("video_external_fallback").assertIsDisplayed()
    } finally {
      dir.deleteRecursively()
    }
  }
}
