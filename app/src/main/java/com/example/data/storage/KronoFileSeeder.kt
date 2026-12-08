package com.example.data.storage

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import com.example.data.local.KronoDatabase
import com.example.data.local.KronoPreferences
import com.example.data.local.NotificationEntity
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistTrackEntity
import com.example.model.NotificationCategory
import com.example.model.NotificationSeverity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.math.PI
import kotlin.math.sin

object KronoFileSeeder {
  const val SEED_VERSION = "kronofiles_v1"

  private val seededRelativeFiles =
    listOf(
      "DCIM/Camera/Neon_Horizon_Capture.png",
      "DCIM/Camera/Obsidian_Skyline_Shot.png",
      "Pictures/Cyber_Vinyl_Cover.png",
      "Downloads/Neon_Horizon_Capture_Copy.png",
      "Music/Yesterday's Echo.wav",
      "Music/Chinna Chinna Aasai.wav",
      "Music/Roja Roja.wav",
      "Music/Kannukkul Nooru Nilava.wav",
      "Music/Puthu Vellai Mazhai.wav",
      "Movies/Krono_Neon_Visualizer.mp4",
      "Documents/KronoFiles_Architecture_Brief.pdf",
      "Documents/Field_Operations_Report.docx",
      "Documents/Storage_Audit_Sheet.xlsx",
      "Documents/clay_preview.html",
      "Documents/theme.css",
      "Documents/controller.js",
      "Documents/Changelog.md",
      "Archives/Project_Assets_Backup.zip",
      "Downloads/KronoFiles_Architecture_Brief_dup.pdf",
      "Downloads/Offline_Media_Pack_HD.zip",
      "Apps/KronoSync_Companion_v2.4.apk",
    )

  private val seededDirs =
    listOf("DCIM/Camera", "DCIM", "Pictures", "Music", "Movies", "Documents", "Archives", "Downloads", "Apps")

  fun removeSeededDemoFiles(rootDir: File) {
    if (!rootDir.exists()) return
    seededRelativeFiles.forEach { rel ->
      val f = File(rootDir, rel)
      if (f.exists() && f.isFile) {
        runCatching { f.delete() }
      }
    }
    seededDirs.forEach { rel ->
      val d = File(rootDir, rel)
      if (d.exists() && d.isDirectory && (d.listFiles()?.isEmpty() == true)) {
        runCatching { d.delete() }
      }
    }
  }

  suspend fun ensureSeeded(
    context: Context,
    rootDir: File,
    database: KronoDatabase,
    prefs: KronoPreferences,
  ) =
    withContext(Dispatchers.IO) {
      val currentSeed = prefs.seededVersion.first()
      if (currentSeed == SEED_VERSION) {
        return@withContext
      }

      rootDir.mkdirs()
      val dcimCamera = File(rootDir, "DCIM/Camera").apply { mkdirs() }
      val pictures = File(rootDir, "Pictures").apply { mkdirs() }
      val music = File(rootDir, "Music").apply { mkdirs() }
      val movies = File(rootDir, "Movies").apply { mkdirs() }
      val documents = File(rootDir, "Documents").apply { mkdirs() }
      val downloads = File(rootDir, "Downloads").apply { mkdirs() }
      val archives = File(rootDir, "Archives").apply { mkdirs() }
      val apps = File(rootDir, "Apps").apply { mkdirs() }

      val now = System.currentTimeMillis()
      val dayMs = 24L * 60L * 60L * 1000L

      // 1. Real PNG Artwork Photos (and intentional duplicate for Smart Cleanup!)
      val photo1 = File(dcimCamera, "Neon_Horizon_Capture.png")
      writeNeonArtPng(photo1, 0xFF00E5FF.toInt(), 0xFF8B5CF6.toInt(), "KRONO // 01")
      photo1.setLastModified(now - 2 * 60 * 60 * 1000L) // Today

      val photo2 = File(dcimCamera, "Obsidian_Skyline_Shot.png")
      writeNeonArtPng(photo2, 0xFFFF9E44.toInt(), 0xFF00E5FF.toInt(), "SKYLINE // 02")
      photo2.setLastModified(now - dayMs - 3600_000L) // Yesterday

      val photo3 = File(pictures, "Cyber_Vinyl_Cover.png")
      writeNeonArtPng(photo3, 0xFF8B5CF6.toInt(), 0xFFFF9E44.toInt(), "VINYL ART")
      photo3.setLastModified(now - 4 * dayMs) // This Week

      // Exact byte-for-byte duplicate in Downloads for Smart Cleanup demonstration
      val dupPhoto = File(downloads, "Neon_Horizon_Capture_Copy.png")
      photo1.copyTo(dupPhoto, overwrite = true)
      dupPhoto.setLastModified(now - 3 * 60 * 60 * 1000L)

      // 2. Real Playable Harmonic Audio Tracks (WAV PCM so Media3 ExoPlayer plays real sound!)
      val tracks =
        listOf(
          Triple("Yesterday's Echo.wav", 261.63, 18),
          Triple("Chinna Chinna Aasai.wav", 293.66, 16),
          Triple("Roja Roja.wav", 329.63, 20),
          Triple("Kannukkul Nooru Nilava.wav", 349.23, 15),
          Triple("Puthu Vellai Mazhai.wav", 392.00, 17),
        )
      val createdTracks = mutableListOf<File>()
      tracks.forEachIndexed { idx, (filename, baseFreq, secs) ->
        val f = File(music, filename)
        writeMelodicWav(f, baseFreq, secs)
        f.setLastModified(now - (idx * dayMs))
        createdTracks.add(f)
      }

      // 3. Real Offline Video Clip (.mp4 via MediaCodec + MediaMuxer)
      val videoFile = File(movies, "Krono_Neon_Visualizer.mp4")
      generateSampleMp4(videoFile)
      videoFile.setLastModified(now - 2 * dayMs)

      // 4. Real Documents, Code, Spreadsheets & PDFs
      val pdfFile = File(documents, "KronoFiles_Architecture_Brief.pdf")
      OfficeDocEngine.exportTextToPdf(
        title = "KronoFiles Offline Storage Architecture",
        content =
          """
          1. Overview
          KronoFiles is a 100% offline tactile Claymorphism file manager.
          
          2. Core Modules
          - Chronos Timeline: Date-grouped media and file stream.
          - Deterministic Smart Search: Zero-AI instant rule filtering.
          - Biometric Safe Vault: Hardware-backed local isolation.
          - Smart Cleanup: Manual-only SHA-256 duplicate & large file control.
          - Vinyl Audio & Video Studio: Media3 playback with gesture HUD.
          - Offline Office Studio: Create, edit, export PDF, and print offline.
          """
            .trimIndent(),
        targetFile = pdfFile,
      )
      pdfFile.setLastModified(now - 45 * 60 * 1000L)

      val docxFile = File(documents, "Field_Operations_Report.docx")
      OfficeDocEngine.writeDocxText(
        docxFile,
        "KronoFiles Offline Field Report\n\nAll local file indexing, PDF exporting, and SHA-256 duplicate audits run strictly offline on-device.\n\nEdit any paragraph here and export directly to PDF or Print.",
      )
      docxFile.setLastModified(now - 10 * dayMs)

      val xlsxFile = File(documents, "Storage_Audit_Sheet.xlsx")
      OfficeDocEngine.writeXlsxGrid(
        xlsxFile,
        listOf(
          listOf("Module", "Status", "Size MB", "Offline"),
          listOf("Chronos Stream", "Active", "18.4", "Yes"),
          listOf("Vinyl Hub", "Ready", "24.2", "Yes"),
          listOf("Safe Vault", "Locked", "12.0", "Yes"),
          listOf("Office Studio", "Ready", "4.8", "Yes"),
        ),
      )
      xlsxFile.setLastModified(now - 12 * dayMs)

      val htmlFile = File(documents, "clay_preview.html")
      htmlFile.writeText(
        """
        <!DOCTYPE html>
        <html lang="en">
        <head>
          <meta charset="UTF-8" />
          <title>KronoFiles Clay Card</title>
          <link rel="stylesheet" href="theme.css" />
        </head>
        <body>
          <section class="clay-panel">
            <h1>KronoFiles Studio</h1>
            <p>100% Offline HTML / CSS / JS Workspace</p>
          </section>
          <script src="controller.js"></script>
        </body>
        </html>
        """
          .trimIndent()
      )
      htmlFile.setLastModified(now - 3 * 60 * 60 * 1000L)

      val cssFile = File(documents, "theme.css")
      cssFile.writeText(
        """
        .clay-panel {
          background: linear-gradient(145deg, #FFFFFF, #F7F9FF, #E2E8F6);
          border: 1px solid rgba(255, 255, 255, 0.9);
          border-radius: 26px;
          box-shadow: 8px 10px 24px rgba(173, 185, 212, 0.55), inset 4px 4px 10px rgba(255, 255, 255, 0.95);
          color: #1E293B;
          padding: 24px;
        }
        """
          .trimIndent()
      )
      cssFile.setLastModified(now - 6 * dayMs)

      val jsFile = File(documents, "controller.js")
      jsFile.writeText(
        """
        // Deterministic local file sorter
        function sortByChronos(items) {
          return [...items].sort((a, b) => b.modifiedMs - a.modifiedMs);
        }
        window.sortByChronos = sortByChronos;
        """
          .trimIndent()
      )
      jsFile.setLastModified(now - 40 * dayMs) // Earlier

      val mdFile = File(documents, "Changelog.md")
      mdFile.writeText(
        """
        # KronoFiles Offline Release Notes
        - Added Chronos Timeline rail grouping
        - Added Retro-Futuristic Vinyl Player with touch scrubbing
        - Added Landscape Left/Right Volume & Brightness gestures
        - Added 100% Offline PDF / DOCX / XLSX / Code Studio
        """
          .trimIndent()
      )
      mdFile.setLastModified(now - 2 * dayMs)

      // 5. Real ZIP Archive & Duplicate Document in Downloads + Large sample bundle
      val zipFile = File(archives, "Project_Assets_Backup.zip")
      ZipOutputStream(FileOutputStream(zipFile)).use { zos ->
        zos.putNextEntry(ZipEntry("readme.txt"))
        zos.write("KronoFiles Backup Bundle — Created Offline\n".toByteArray())
        zos.closeEntry()
        zos.putNextEntry(ZipEntry("clay_preview.html"))
        zos.write(htmlFile.readBytes())
        zos.closeEntry()
      }
      zipFile.setLastModified(now - 5 * dayMs)

      // Intentional duplicate PDF in Downloads
      val dupPdf = File(downloads, "KronoFiles_Architecture_Brief_dup.pdf")
      pdfFile.copyTo(dupPdf, overwrite = true)
      dupPdf.setLastModified(now - 50 * 60 * 1000L)

      // Large sample archive/media cache in Downloads (~6.4 MB) for Large Files cleanup demo
      val largeArchive = File(downloads, "Offline_Media_Pack_HD.zip")
      ZipOutputStream(FileOutputStream(largeArchive)).use { zos ->
        zos.setLevel(0) // Store uncompressed so size is cleanly ~6 MB for Large File cleanup list
        zos.putNextEntry(ZipEntry("ambient_pack.bin"))
        val block = ByteArray(64 * 1024) { (it % 251).toByte() }
        repeat(96) { zos.write(block) }
        zos.closeEntry()
      }
      largeArchive.setLastModified(now - 14 * dayMs)

      // 6. APK Archive Package entry (read-only metadata inspection, no install permission)
      val apkStub = File(apps, "KronoSync_Companion_v2.4.apk")
      ZipOutputStream(FileOutputStream(apkStub)).use { zos ->
        zos.putNextEntry(ZipEntry("META-INF/MANIFEST.MF"))
        zos.write("Manifest-Version: 1.0\nPackage: com.kronofiles.companion\nVersion: 2.4.0\n".toByteArray())
        zos.closeEntry()
      }
      apkStub.setLastModified(now - 45 * dayMs)

      // Seed Default Playlists in Room
      val playlistDao = database.playlistDao()
      val existingPlaylists = playlistDao.observePlaylists().first()
      if (existingPlaylists.isEmpty() && createdTracks.isNotEmpty()) {
        val p1Id = playlistDao.insertPlaylist(PlaylistEntity(name = "Golden Hits Vol.1"))
        val metadataList =
          listOf(
            Triple("Yesterday's Echo", "Ilayaraja", "Golden Hits Vol.1"),
            Triple("Chinna Chinna Aasai", "A.R. Rahman", "Roja Classics"),
            Triple("Roja Roja", "Ilayaraja", "Golden Hits Vol.1"),
            Triple("Kannukkul Nooru Nilava", "Ilayaraja", "Golden Hits Vol.1"),
            Triple("Puthu Vellai Mazhai", "A.R. Rahman", "Roja Classics"),
          )
        createdTracks.forEachIndexed { idx, file ->
          val (title, artist, album) = metadataList.getOrElse(idx) { Triple(file.nameWithoutExtension, "Krono Synth", "Local Audio") }
          playlistDao.insertTrack(
            PlaylistTrackEntity(
              playlistId = p1Id,
              filePath = file.absolutePath,
              title = title,
              artist = artist,
              album = album,
              durationMs = (15 + idx) * 1000L,
              sortOrder = idx,
            )
          )
        }
      }

      // Seed Initial Notifications in Room
      val notifDao = database.notificationDao()
      if (notifDao.observeNotifications().first().isEmpty()) {
        notifDao.insertNotification(
          NotificationEntity(
            title = "2 Duplicate File Groups Detected",
            message = "Identical copies found across DCIM and Downloads. Review manually in Smart Cleanup.",
            category = NotificationCategory.STORAGE_DUPLICATES,
            severity = NotificationSeverity.WARNING,
            actionLabel = "Review Duplicates",
            actionRoute = "cleanup_duplicates",
            createdAt = now - 15 * 60 * 1000L,
          )
        )
        notifDao.insertNotification(
          NotificationEntity(
            title = "Chronos Index Synchronized",
            message = "All offline folders, media waveforms, and documents are indexed locally.",
            category = NotificationCategory.ACTIVITY,
            severity = NotificationSeverity.CYAN_INFO,
            actionLabel = "Open Cleanup",
            actionRoute = "cleanup",
            createdAt = now - 2 * 60 * 60 * 1000L,
          )
        )
      }

      prefs.setSeededVersion(SEED_VERSION)
    }

  private fun writeNeonArtPng(file: File, c1: Int, c2: Int, label: String) {
    val w = 480
    val h = 480
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val bgPaint =
      Paint().apply {
        shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), 0xFF07090F.toInt(), 0xFF11172B.toInt(), Shader.TileMode.CLAMP)
      }
    canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)

    val ringPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 18f
        shader = LinearGradient(60f, 60f, w - 60f, h - 60f, c1, c2, Shader.TileMode.CLAMP)
      }
    canvas.drawCircle(w / 2f, h / 2f, 130f, ringPaint)

    val innerPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 4f
        color = Color.argb(140, 255, 255, 255)
      }
    canvas.drawCircle(w / 2f, h / 2f, 88f, innerPaint)

    val textPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 26f
        textAlign = Paint.Align.CENTER
      }
    canvas.drawText(label, w / 2f, h / 2f + 10f, textPaint)

    FileOutputStream(file).use { out -> bmp.compress(Bitmap.CompressFormat.PNG, 95, out) }
    bmp.recycle()
  }

  private fun writeMelodicWav(file: File, baseFreq: Double, durationSec: Int) {
    val sampleRate = 22050
    val numSamples = sampleRate * durationSec
    val pcmBytes = ByteArray(numSamples * 2)
    val notes = doubleArrayOf(1.0, 1.125, 1.25, 1.5, 1.333, 1.25, 1.125, 1.0)

    for (i in 0 until numSamples) {
      val t = i.toDouble() / sampleRate
      val beatIdx = ((t * 1.5).toInt()) % notes.size
      val freq = baseFreq * notes[beatIdx]
      val notePhase = (t * 1.5) - (t * 1.5).toInt()
      val env = (1.0 - notePhase * 0.65) * 0.35
      val sample =
        (sin(2.0 * PI * freq * t) * 0.65 +
          sin(2.0 * PI * freq * 1.5 * t) * 0.25 +
          sin(2.0 * PI * (freq * 0.5) * t) * 0.2) * env
      val pcmVal = (sample * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
      pcmBytes[i * 2] = (pcmVal.toInt() and 0xFF).toByte()
      pcmBytes[i * 2 + 1] = ((pcmVal.toInt() shr 8) and 0xFF).toByte()
    }

    val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
      put("RIFF".toByteArray())
      putInt(36 + pcmBytes.size)
      put("WAVE".toByteArray())
      put("fmt ".toByteArray())
      putInt(16)
      putShort(1) // PCM
      putShort(1) // Mono
      putInt(sampleRate)
      putInt(sampleRate * 2)
      putShort(2)
      putShort(16)
      put("data".toByteArray())
      putInt(pcmBytes.size)
    }.array()

    FileOutputStream(file).use { out ->
      out.write(header)
      out.write(pcmBytes)
    }
  }

  internal data class EncodedSample(
    val bytes: ByteArray,
    val presentationTimeUs: Long,
    val flags: Int,
  )

  private fun generateSampleMp4(outputFile: File) {
    runCatching {
      val width = 320
      val height = 240
      val bitRate = 400_000
      val frameRate = 15
      val durationFrames = 45 // 3 seconds

      val (outputFormat, samples) = encodeVisualizerFrames(width, height, bitRate, frameRate, durationFrames)
      if (outputFormat == null || samples.isEmpty()) {
        return
      }
      writeMuxedMp4Safely(outputFile, outputFormat, samples)
    }.onFailure {
      if (outputFile.exists() && outputFile.length() == 0L) {
        runCatching { outputFile.delete() }
      }
    }
  }

  private fun encodeVisualizerFrames(
    width: Int,
    height: Int,
    bitRate: Int,
    frameRate: Int,
    durationFrames: Int,
  ): Pair<MediaFormat?, List<EncodedSample>> {
    val format =
      MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
        setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible)
        setInteger(MediaFormat.KEY_BIT_RATE, bitRate)
        setInteger(MediaFormat.KEY_FRAME_RATE, frameRate)
        setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
      }

    var encoder: MediaCodec? = null
    val samples = mutableListOf<EncodedSample>()
    var encodedFormat: MediaFormat? = null
    var codecConfigBytes: ByteArray? = null
    var lastPtsUs = -1L

    try {
      encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
      encoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
      encoder.start()

      val bufferInfo = MediaCodec.BufferInfo()
      val frameDurationUs = 1_000_000L / frameRate
      var eosSent = false
      var framesQueued = 0
      var idleIterations = 0
      var totalIterations = 0

      while (totalIterations++ < 1200 && idleIterations < 200) {
        if (!eosSent) {
          val inputIdx = encoder.dequeueInputBuffer(5_000L)
          if (inputIdx >= 0) {
            if (framesQueued < durationFrames) {
              val ptsUs = framesQueued * frameDurationUs
              val image = runCatching { encoder.getInputImage(inputIdx) }.getOrNull()
              if (image != null) {
                fillVisualizerYuvFrame(image, width, height, framesQueued)
                image.close()
                val bufSize =
                  runCatching { encoder.getInputBuffer(inputIdx)?.capacity() }
                    .getOrNull()
                    ?.takeIf { it > 0 }
                    ?: (width * height * 3 / 2)
                encoder.queueInputBuffer(inputIdx, 0, bufSize, ptsUs, 0)
                framesQueued++
              } else {
                encoder.queueInputBuffer(inputIdx, 0, 0, ptsUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                eosSent = true
              }
            } else {
              val eosPts = framesQueued * frameDurationUs
              encoder.queueInputBuffer(inputIdx, 0, 0, eosPts, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
              eosSent = true
            }
          }
        }

        val status = encoder.dequeueOutputBuffer(bufferInfo, 5_000L)
        when {
          status == MediaCodec.INFO_TRY_AGAIN_LATER -> {
            if (eosSent) idleIterations++ else idleIterations = 0
          }
          status == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
            encodedFormat = encoder.outputFormat
            idleIterations = 0
          }
          status >= 0 -> {
            idleIterations = 0
            val outBuf = encoder.getOutputBuffer(status)
            val isConfig = (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0
            if (outBuf != null && bufferInfo.size > 0) {
              outBuf.position(bufferInfo.offset)
              outBuf.limit(bufferInfo.offset + bufferInfo.size)
              val copy = ByteArray(bufferInfo.size)
              outBuf.get(copy)
              if (isConfig) {
                val existing = codecConfigBytes
                codecConfigBytes = if (existing == null) copy else existing + copy
              } else {
                val safePts = maxOf(bufferInfo.presentationTimeUs, lastPtsUs + 1L).coerceAtLeast(0L)
                lastPtsUs = safePts
                val cleanFlags =
                  if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_KEY_FRAME) != 0) {
                    MediaCodec.BUFFER_FLAG_KEY_FRAME
                  } else {
                    0
                  }
                samples.add(
                  EncodedSample(
                    bytes = copy,
                    presentationTimeUs = safePts,
                    flags = cleanFlags,
                  )
                )
              }
            }
            val sawEos = (bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0
            encoder.releaseOutputBuffer(status, false)
            if (sawEos) break
          }
        }
      }
    } finally {
      encoder?.let { codec ->
        runCatching { codec.stop() }
        runCatching { codec.release() }
      }
    }

    val resolvedFormat =
      encodedFormat ?: MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height)
    injectCodecConfigIfNeeded(resolvedFormat, codecConfigBytes)

    return resolvedFormat to samples
  }

  internal fun injectCodecConfigIfNeeded(format: MediaFormat, codecConfigBytes: ByteArray?) {
    if (codecConfigBytes == null || codecConfigBytes.isEmpty()) return
    val hasCsd0 =
      runCatching { format.containsKey("csd-0") && (format.getByteBuffer("csd-0")?.remaining() ?: 0) > 0 }
        .getOrDefault(false)
    if (hasCsd0) return

    // Split concatenated Annex-B NAL units into SPS (csd-0) and PPS (csd-1) when available
    val startOffsets = mutableListOf<Int>()
    var i = 0
    while (i + 3 < codecConfigBytes.size) {
      if (codecConfigBytes[i] == 0.toByte() && codecConfigBytes[i + 1] == 0.toByte()) {
        if (codecConfigBytes[i + 2] == 1.toByte()) {
          startOffsets.add(i)
          i += 3
          continue
        } else if (i + 4 < codecConfigBytes.size &&
          codecConfigBytes[i + 2] == 0.toByte() &&
          codecConfigBytes[i + 3] == 1.toByte()
        ) {
          startOffsets.add(i)
          i += 4
          continue
        }
      }
      i++
    }
    if (startOffsets.size >= 2) {
      val sps = codecConfigBytes.copyOfRange(startOffsets[0], startOffsets[1])
      val pps = codecConfigBytes.copyOfRange(startOffsets[1], codecConfigBytes.size)
      format.setByteBuffer("csd-0", ByteBuffer.wrap(sps))
      format.setByteBuffer("csd-1", ByteBuffer.wrap(pps))
    } else {
      format.setByteBuffer("csd-0", ByteBuffer.wrap(codecConfigBytes))
    }
  }

  private fun fillVisualizerYuvFrame(
    image: android.media.Image,
    width: Int,
    height: Int,
    frameIdx: Int,
  ) {
    val planes = image.planes
    if (planes.size < 3) return

    val yPlane = planes[0]
    val uPlane = planes[1]
    val vPlane = planes[2]
    val yBuf = yPlane.buffer
    val uBuf = uPlane.buffer
    val vBuf = vPlane.buffer

    val yRowStride = yPlane.rowStride
    val yPixelStride = yPlane.pixelStride
    val uRowStride = uPlane.rowStride
    val uPixelStride = uPlane.pixelStride
    val vRowStride = vPlane.rowStride
    val vPixelStride = vPlane.pixelStride

    val cx = width / 2
    val cy = height / 2
    val pulseRadius = 38 + (16.0 * sin(frameIdx * 0.25)).toInt()
    val minR2 = (pulseRadius - 4) * (pulseRadius - 4)
    val maxR2 = (pulseRadius + 4) * (pulseRadius + 4)
    val barHalfW = 14 + (frameIdx % 20)

    for (row in 0 until height) {
      val dy = row - cy
      val dy2 = dy * dy
      val yRowBase = row * yRowStride
      val isCenterBarRow = row in (height - 32)..(height - 22)
      for (col in 0 until width) {
        val dx = col - cx
        val r2 = dx * dx + dy2
        val onRing = r2 in minR2..maxR2
        val onBar = isCenterBarRow && kotlin.math.abs(dx) <= barHalfW * 3
        val yVal =
          when {
            onRing -> 210
            onBar -> 185
            else -> 18
          }
        yBuf.put(yRowBase + col * yPixelStride, yVal.toByte())
      }
    }

    val chromaW = width / 2
    val chromaH = height / 2
    for (row in 0 until chromaH) {
      val dy = row * 2 - cy
      val dy2 = dy * dy
      val uRowBase = row * uRowStride
      val vRowBase = row * vRowStride
      val isCenterBarRow = (row * 2) in (height - 32)..(height - 22)
      for (col in 0 until chromaW) {
        val dx = col * 2 - cx
        val r2 = dx * dx + dy2
        val onRing = r2 in minR2..maxR2
        val onBar = isCenterBarRow && kotlin.math.abs(dx) <= barHalfW * 3
        val uVal: Int
        val vVal: Int
        when {
          onRing -> {
            // Cyan ring
            uVal = 178
            vVal = 72
          }
          onBar -> {
            // Amber accent bar
            uVal = 70
            vVal = 188
          }
          else -> {
            // Deep obsidian tint
            uVal = 134
            vVal = 124
          }
        }
        uBuf.put(uRowBase + col * uPixelStride, uVal.toByte())
        vBuf.put(vRowBase + col * vPixelStride, vVal.toByte())
      }
    }
  }

  internal fun writeMuxedMp4Safely(
    outputFile: File,
    trackFormat: MediaFormat,
    samples: List<EncodedSample>,
  ): Boolean {
    if (samples.isEmpty()) return false
    val nonEmptySamples = samples.filter { it.bytes.isNotEmpty() }
    if (nonEmptySamples.isEmpty()) return false

    val mime = runCatching { trackFormat.getString(MediaFormat.KEY_MIME) }.getOrNull().orEmpty()
    if (mime.isBlank()) return false
    val requiresCsd0 =
      mime == MediaFormat.MIMETYPE_VIDEO_AVC ||
        mime == MediaFormat.MIMETYPE_VIDEO_HEVC ||
        mime == MediaFormat.MIMETYPE_VIDEO_MPEG4
    if (requiresCsd0) {
      val hasCsd0 =
        runCatching { trackFormat.containsKey("csd-0") && (trackFormat.getByteBuffer("csd-0")?.remaining() ?: 0) > 0 }
          .getOrDefault(false)
      if (!hasCsd0) return false
    }

    val validSamples =
      if (mime.startsWith("video/")) {
        val firstKeyIdx = nonEmptySamples.indexOfFirst { (it.flags and MediaCodec.BUFFER_FLAG_KEY_FRAME) != 0 }
        if (firstKeyIdx < 0) return false
        nonEmptySamples.subList(firstKeyIdx, nonEmptySamples.size)
      } else {
        nonEmptySamples
      }
    if (validSamples.isEmpty()) return false

    val parent = outputFile.parentFile
    parent?.mkdirs()
    val tempFile = File(parent ?: outputFile.absoluteFile.parentFile, "${outputFile.name}.tmp")
    if (tempFile.exists()) runCatching { tempFile.delete() }

    var muxer: MediaMuxer? = null
    var muxerStarted = false
    var samplesWritten = 0
    return try {
      muxer = MediaMuxer(tempFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
      val trackIndex = muxer.addTrack(trackFormat)
      if (trackIndex < 0) return false
      muxer.start()
      muxerStarted = true
      val info = MediaCodec.BufferInfo()
      val basePts = validSamples.first().presentationTimeUs.coerceAtLeast(0L)
      var prevPts = -1L
      for (sample in validSamples) {
        val normalizedPts = maxOf((sample.presentationTimeUs - basePts).coerceAtLeast(0L), prevPts + 1L)
        prevPts = normalizedPts
        val cleanFlags =
          if ((sample.flags and MediaCodec.BUFFER_FLAG_KEY_FRAME) != 0) {
            MediaCodec.BUFFER_FLAG_KEY_FRAME
          } else {
            0
          }
        info.set(0, sample.bytes.size, normalizedPts, cleanFlags)
        muxer.writeSampleData(trackIndex, ByteBuffer.wrap(sample.bytes), info)
        samplesWritten++
      }
      if (muxerStarted) {
        muxerStarted = false
        if (samplesWritten > 0) {
          muxer.stop()
        }
      }
      muxer.release()
      muxer = null

      if (samplesWritten > 0 && tempFile.exists() && tempFile.length() > 0L) {
        if (outputFile.exists()) runCatching { outputFile.delete() }
        tempFile.renameTo(outputFile) || runCatching {
          tempFile.copyTo(outputFile, overwrite = true)
          tempFile.delete()
          true
        }.getOrDefault(false)
      } else {
        runCatching { tempFile.delete() }
        false
      }
    } catch (_: Throwable) {
      runCatching { tempFile.delete() }
      false
    } finally {
      muxer?.let { m ->
        if (muxerStarted) {
          muxerStarted = false
          if (samplesWritten > 0) {
            runCatching { m.stop() }
          }
        }
        runCatching { m.release() }
      }
      if (tempFile.exists()) {
        runCatching { tempFile.delete() }
      }
    }
  }
}
