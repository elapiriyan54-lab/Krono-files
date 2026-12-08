package com.example

import android.app.Application
import android.content.ComponentName
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.os.Binder
import android.os.Looper
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.FileTagNoteEntity
import com.example.data.local.KronoDatabase
import com.example.data.local.KronoPreferences
import com.example.data.network.KronoWifiTransferServer
import com.example.data.storage.KronoStorageRepository
import com.example.data.storage.OfflinePdfImageTools
import com.example.media.AbLoopHelper
import com.example.media.KronoPlaybackService
import com.example.model.AbLoopState
import com.example.model.FileKind
import com.example.model.FolderAnalyzerUiState
import com.example.model.FolderSizeInfo
import com.example.model.ImageCompressPreset
import com.example.model.KronoFileItem
import com.example.model.SearchDateFilter
import com.example.model.SearchSizeFilter
import com.example.model.SearchTypeFilter
import com.example.model.VaultAutoLockDelay
import com.example.model.WifiSharedItem
import com.example.model.WifiTransferEvent
import com.example.model.WifiTransferUiState
import com.example.ui.components.AbLoopControlBar
import com.example.ui.components.FileTagNoteEditorDialog
import com.example.ui.screens.FolderSizeAnalyzerScreen
import com.example.ui.screens.WifiTransferScreen
import com.example.ui.theme.KronoFilesTheme
import com.example.viewmodel.KronoViewModel
import com.example.viewmodel.PlayerViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class KronoSixFeaturesVerificationTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun feature1_fileTagNotesDaoCrudCascadeAndSearchMatching() = runBlocking {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val db =
      Room.inMemoryDatabaseBuilder(app, KronoDatabase::class.java)
        .allowMainThreadQueries()
        .build()
    try {
      val repo = KronoStorageRepository(app, db)
      val dao = db.fileTagNoteDao()
      val sandbox = File(app.filesDir, "KronoStorage").apply { mkdirs() }
      val workDir = File(sandbox, "TagTest_${System.currentTimeMillis()}").apply { mkdirs() }
      val dstRel = "TagDest_${System.currentTimeMillis()}"
      val docFile = File(workDir, "quarter_report.pdf").apply { writeText("PDF placeholder") }
      val otherFile = File(workDir, "holiday_photo.jpg").apply { writeText("IMG placeholder") }

      try {
        dao.upsert(
          FileTagNoteEntity(
            filePath = docFile.absolutePath,
            tagLabel = "#Invoice",
            tagColorHex = 0xFFB45309,
            stickyNote = "Pay vendor before Friday",
          )
        )
        dao.upsert(
          FileTagNoteEntity(
            filePath = otherFile.absolutePath,
            tagLabel = "#Personal",
            tagColorHex = 0xFF059669,
            stickyNote = "Trip memories",
          )
        )

        val tagsMap = dao.observeAll().first().associateBy { it.filePath }
        val items = listOf(repo.toFileItem(docFile), repo.toFileItem(otherFile))

        // Match by sticky note text
        val byNote =
          repo.searchFilesDeterministic(
            allFiles = items,
            query = "vendor",
            typeFilter = SearchTypeFilter.ALL,
            sizeFilter = SearchSizeFilter.ANY,
            dateFilter = SearchDateFilter.ANY,
            scopeFolderRelativePath = null,
            tagsByPath = tagsMap,
            tagFilter = null,
          )
        assertEquals(listOf(docFile.absolutePath), byNote.map { it.absolutePath })

        // Filter strictly by tagFilter
        val byTag =
          repo.searchFilesDeterministic(
            allFiles = items,
            query = "",
            typeFilter = SearchTypeFilter.ALL,
            sizeFilter = SearchSizeFilter.ANY,
            dateFilter = SearchDateFilter.ANY,
            scopeFolderRelativePath = null,
            tagsByPath = tagsMap,
            tagFilter = "#invoice",
          )
        assertEquals(listOf(docFile.absolutePath), byTag.map { it.absolutePath })

        // Path cascade on renameFile
        val renamed = repo.renameFile(repo.toFileItem(docFile), "quarter_report_final.pdf")
        assertTrue(renamed.isSuccess)
        val renamedItem = renamed.getOrThrow()
        assertNull(dao.getByPath(docFile.absolutePath))
        val afterRename = dao.getByPath(renamedItem.absolutePath)
        assertNotNull(afterRename)
        assertEquals("#Invoice", afterRename?.tagLabel)
        assertEquals("Pay vendor before Friday", afterRename?.stickyNote)

        // Path cascade on moveFile
        val moved = repo.moveFile(renamedItem, dstRel)
        assertTrue(moved.isSuccess)
        val movedItem = moved.getOrThrow()
        assertNull(dao.getByPath(renamedItem.absolutePath))
        val afterMove = dao.getByPath(movedItem.absolutePath)
        assertNotNull(afterMove)
        assertEquals("#Invoice", afterMove?.tagLabel)

        // Cleanup cascade on deleteFiles
        repo.deleteFiles(listOf(movedItem.absolutePath))
        assertNull(dao.getByPath(movedItem.absolutePath))
      } finally {
        workDir.deleteRecursively()
        File(sandbox, dstRel).deleteRecursively()
      }
    } finally {
      db.close()
    }
  }

  @Test
  fun feature2_offlinePdfAndImageToolsValidationAndProcessing() = runBlocking {
    val app = ApplicationProvider.getApplicationContext<Application>()

    // 1. Page range parser validation
    assertEquals(1..1, OfflinePdfImageTools.parsePageRange("1", 5).getOrThrow())
    assertEquals(2..4, OfflinePdfImageTools.parsePageRange("2-4", 5).getOrThrow())
    assertTrue(OfflinePdfImageTools.parsePageRange("0-2", 5).isFailure)
    assertTrue(OfflinePdfImageTools.parsePageRange("4-2", 5).isFailure)
    assertTrue(OfflinePdfImageTools.parsePageRange("1-6", 5).isFailure)
    assertTrue(OfflinePdfImageTools.parsePageRange("abc", 5).isFailure)
    assertTrue(OfflinePdfImageTools.parsePageRange("1", 0).isFailure)

    val tmpDir = File(app.cacheDir, "pdf_img_test_${System.currentTimeMillis()}").apply { mkdirs() }
    try {
      // Create a 1200x900 PNG with transparency so alpha-flattening & scaling run cleanly
      val pngFile = File(tmpDir, "sample_art.png")
      val bmp = Bitmap.createBitmap(1200, 900, Bitmap.Config.ARGB_8888).apply {
        eraseColor(Color.argb(180, 3, 105, 161))
      }
      FileOutputStream(pngFile).use { fos ->
        bmp.compress(Bitmap.CompressFormat.PNG, 100, fos)
      }
      bmp.recycle()

      val pngItem =
        KronoFileItem(
          id = pngFile.absolutePath,
          name = pngFile.name,
          absolutePath = pngFile.absolutePath,
          relativePath = pngFile.name,
          parentRelativePath = "",
          isDirectory = false,
          sizeBytes = pngFile.length(),
          lastModifiedMs = pngFile.lastModified(),
          extension = "png",
          kind = FileKind.IMAGE,
        )

      // 2. Compress/resize image without overwriting original
      val compressedRes =
        OfflinePdfImageTools.compressOrResizeImage(
          context = app,
          image = pngItem,
          preset = ImageCompressPreset.TINY,
          outputDir = tmpDir,
        )
      assertTrue("Image compression failed: ${compressedRes.exceptionOrNull()}", compressedRes.isSuccess)
      val outJpg = compressedRes.getOrThrow()
      assertTrue(outJpg.exists() && outJpg.length() > 0L)
      assertTrue(pngFile.exists()) // Original intact
      assertTrue(outJpg.name.endsWith("_compressed.jpg"))
      val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      BitmapFactory.decodeFile(outJpg.absolutePath, opts)
      assertTrue("Expected longest edge <= 800, got ${opts.outWidth}x${opts.outHeight}", maxOf(opts.outWidth, opts.outHeight) <= 800)

      // 3. Images to single PDF
      val pdfRes =
        OfflinePdfImageTools.imagesToSinglePdf(
          context = app,
          images = listOf(pngItem),
          outputDir = tmpDir,
          outputBaseName = "TestImagesBundle",
        )
      assertTrue("Images->PDF failed: ${pdfRes.exceptionOrNull()}", pdfRes.isSuccess)
      val outPdf = pdfRes.getOrThrow()
      assertTrue(outPdf.exists() && outPdf.length() > 0L)
      val header = outPdf.inputStream().use { ins ->
        val buf = ByteArray(5)
        ins.read(buf)
        String(buf, StandardCharsets.US_ASCII)
      }
      assertEquals("%PDF-", header)
    } finally {
      tmpDir.deleteRecursively()
    }
  }

  @Test
  fun feature3_abLoopHelperAndPlayerViewModelHandoff() {
    val app = ApplicationProvider.getApplicationContext<Application>()
    shadowOf(app).setComponentNameAndServiceForBindService(
      ComponentName(app, KronoPlaybackService::class.java),
      Binder(),
    )
    val pvm = PlayerViewModel(app)
    try {
      // Pure AbLoopHelper math checks
      var loop = AbLoopState()
      loop = AbLoopHelper.setPointA(loop, 12_000L, 60_000L)
      assertEquals(12_000L, loop.pointAMs)
      assertFalse(loop.enabled)

      // Reverse B < A auto-orders A and B cleanly
      loop = AbLoopHelper.setPointB(loop, 5_000L, 60_000L)
      assertEquals(5_000L, loop.pointAMs)
      assertEquals(12_000L, loop.pointBMs)
      assertTrue(loop.enabled)
      assertTrue(loop.isConfigured)

      assertNull(AbLoopHelper.resolveLoopSeekMs(9_000L, 60_000L, loop))
      assertEquals(5_000L, AbLoopHelper.resolveLoopSeekMs(12_000L, 60_000L, loop))
      assertEquals(5_000L, AbLoopHelper.resolveLoopSeekMs(14_500L, 60_000L, loop))

      val toggledOff = AbLoopHelper.toggleLoop(loop)
      assertFalse(toggledOff.enabled)
      assertNull(AbLoopHelper.resolveLoopSeekMs(14_500L, 60_000L, toggledOff))

      // PlayerViewModel A-B loop & handoffVideoToBackgroundAudio
      pvm.handoffVideoToBackgroundAudio(
        videoPath = "/storage/emulated/0/Movies/lecture.mp4",
        title = "Lecture Clip",
        startPositionMs = 24_000L,
        abLoop = loop,
      )

      val st = pvm.audioState.value
      assertEquals("Lecture Clip", st.currentTrack?.title)
      assertEquals("/storage/emulated/0/Movies/lecture.mp4", st.backgroundVideoSource?.videoPath)
      assertEquals(24_000L, st.positionMs)
      assertEquals(loop, st.abLoop)

      pvm.toggleAbLoop()
      assertFalse(pvm.audioState.value.abLoop.enabled)
      pvm.clearAbLoop()
      assertEquals(AbLoopState(), pvm.audioState.value.abLoop)
      pvm.clearBackgroundVideoSource()
      assertNull(pvm.audioState.value.backgroundVideoSource)
    } finally {
      val onCleared = pvm.javaClass.getDeclaredMethod("onCleared")
      onCleared.isAccessible = true
      onCleared.invoke(pvm)
    }
  }

  @Test
  fun feature4_vaultAutoLockDelayPreferencesAndPreviewWipe() = runBlocking {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val prefs = KronoPreferences(app)
    val vm = KronoViewModel(app)

    val tempPreview = File(app.cacheDir, "vault_preview").apply { mkdirs() }
    val secretPreview = File(tempPreview, "decrypted_secret.txt").apply { writeText("secret") }
    assertTrue(secretPreview.exists())

    // Immediate delay locks synchronously and deletes preview cache
    vm.setVaultAutoLockDelay(VaultAutoLockDelay.IMMEDIATE)
    vm.onBiometricSucceeded("Test Unlock")
    assertTrue(vm.vault.value.isUnlocked)
    vm.onVaultOrAppBackgrounded()
    assertFalse(vm.vault.value.isUnlocked)
    assertFalse("Temp vault preview file should be wiped on lock", secretPreview.exists())

    // Timed delay stays unlocked if resumed immediately before elapsed window
    vm.setVaultAutoLockDelay(VaultAutoLockDelay.MINUTES_5)
    vm.onBiometricSucceeded("Test Unlock 5m")
    vm.onVaultOrAppBackgrounded()
    assertTrue("Vault should remain unlocked within 5-minute delay", vm.vault.value.isUnlocked)
    vm.onVaultOrAppResumed()
    assertTrue("Resuming before delay expires should cancel pending auto-lock", vm.vault.value.isUnlocked)

    // Reset preference back cleanly
    vm.setVaultAutoLockDelay(VaultAutoLockDelay.IMMEDIATE)
    delay(60L)
    vm.lockVaultImmediately()
  }

  @Test
  fun feature5_wifiTransferServerHttpPortalDownloadUploadAndSanitization() = runBlocking {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val rootTmp = File(app.cacheDir, "wifi_test_${System.currentTimeMillis()}").apply { mkdirs() }
    val uploadsDir = File(rootTmp, "Uploads").apply { mkdirs() }
    val sourceFile = File(rootTmp, "hello_lan.txt").apply { writeText("Offline Wi-Fi Payload!") }
    val loggedEvents = mutableListOf<Triple<String, String, Long>>()
    val server =
      KronoWifiTransferServer(
        context = app,
        uploadsDir = uploadsDir,
        onEvent = { dir, name, bytes -> loggedEvents += Triple(dir, name, bytes) },
      )
    try {
      // Security: path traversal upload name must be stripped to safe basename
      val sanitized = KronoWifiTransferServer.sanitizeUploadFileName("../../etc/passwd")
      assertFalse(sanitized.contains(".."))
      assertFalse(sanitized.contains("/"))
      assertEquals("passwd", sanitized)

      val xssNameItem =
        WifiSharedItem(
          id = "1",
          name = "<script>alert(1)</script>.txt",
          absolutePath = sourceFile.absolutePath,
          relativePath = sourceFile.name,
          sizeBytes = sourceFile.length(),
          extension = "txt",
        )
      server.updateSharedItems(listOf(xssNameItem))
      val started = server.start(0)
      assertTrue(started.isSuccess)
      val port = server.localPort
      assertTrue(port > 0)

      // 1. GET / HTML portal with XSS escaping
      val getPortalConn = URL("http://127.0.0.1:$port/").openConnection() as HttpURLConnection
      assertEquals(200, getPortalConn.responseCode)
      val html = getPortalConn.inputStream.bufferedReader().readText()
      assertTrue(html.contains("KronoFiles Wi-Fi Transfer"))
      assertFalse("Unescaped script tag must not appear", html.contains("<script>alert(1)</script>"))
      assertTrue(html.contains("&lt;script&gt;alert(1)&lt;/script&gt;"))

      // 2. GET /download?id=0 streams exact bytes
      val dlConn = URL("http://127.0.0.1:$port/download?id=0").openConnection() as HttpURLConnection
      assertEquals(200, dlConn.responseCode)
      val downloaded = dlConn.inputStream.bufferedReader().readText()
      assertEquals("Offline Wi-Fi Payload!", downloaded)

      // 3. POST /upload multipart saves file cleanly to Uploads/
      val boundary = "----KronoTestBoundary123"
      val uploadBody =
        buildString {
          append("--").append(boundary).append("\r\n")
          append("Content-Disposition: form-data; name=\"file\"; filename=\"../browser_note.txt\"\r\n")
          append("Content-Type: text/plain\r\n\r\n")
          append("Uploaded from LAN browser!")
          append("\r\n--").append(boundary).append("--\r\n")
        }.toByteArray(StandardCharsets.UTF_8)

      val upConn =
        (URL("http://127.0.0.1:$port/upload").openConnection() as HttpURLConnection).apply {
          requestMethod = "POST"
          doOutput = true
          setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
          setFixedLengthStreamingMode(uploadBody.size)
        }
      upConn.outputStream.use { it.write(uploadBody) }
      assertEquals(200, upConn.responseCode)
      val uploadedFile = File(uploadsDir, "browser_note.txt")
      assertTrue("Uploaded file should exist in Uploads/", uploadedFile.exists())
      assertEquals("Uploaded from LAN browser!", uploadedFile.readText())
      assertTrue(loggedEvents.any { it.first == "DOWNLOAD" && it.second == "<script>alert(1)</script>.txt" })
      assertTrue(loggedEvents.any { it.first == "UPLOAD" && it.second == "browser_note.txt" })
    } finally {
      server.stop()
      rootTmp.deleteRecursively()
    }
  }

  @Test
  fun feature6_folderSizeAnalyzerRanksDescendingAndExcludesSystemDirs() = runBlocking {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val db = KronoDatabase.getInstance(app)
    val repo = KronoStorageRepository(app, db)
    val sandbox = File(app.filesDir, "KronoStorage").apply { mkdirs() }
    val bigDir = File(sandbox, "AnalyzerBig_${System.currentTimeMillis()}").apply { mkdirs() }
    val smallDir = File(sandbox, "AnalyzerSmall_${System.currentTimeMillis()}").apply { mkdirs() }
    val trashDir = repo.trashDir

    try {
      File(bigDir, "big.bin").writeBytes(ByteArray(4096))
      File(smallDir, "small.bin").writeBytes(ByteArray(512))
      File(trashDir, "trashed_secret.bin").writeBytes(ByteArray(8192))

      val (totalBytes, infos) = repo.analyzeFolderSizes()
      assertTrue(totalBytes >= 4608L)
      assertFalse(infos.any { it.name == ".trash" || it.name == ".vault" })

      val bigIdx = infos.indexOfFirst { it.name == bigDir.name }
      val smallIdx = infos.indexOfFirst { it.name == smallDir.name }
      assertTrue("Expected both analyzer folders present", bigIdx >= 0 && smallIdx >= 0)
      assertTrue("Expected larger folder ranked earlier", bigIdx < smallIdx)
      assertEquals(4096L, infos[bigIdx].totalBytes)
      assertEquals(512L, infos[smallIdx].totalBytes)
      val sumFractions = infos.sumOf { it.fractionOfRoot.toDouble() }
      assertTrue("Fractions should sum near 1.0, got $sumFractions", sumFractions in 0.98..1.02)
    } finally {
      bigDir.deleteRecursively()
      smallDir.deleteRecursively()
      File(trashDir, "trashed_secret.bin").delete()
    }
  }

  @Test
  fun folderSizeAnalyzerScreenRendersClaySummaryAndBars() {
    composeTestRule.setContent {
      KronoFilesTheme {
        FolderSizeAnalyzerScreen(
          state =
            FolderAnalyzerUiState(
              isScanning = false,
              totalScannedBytes = 2048L,
              folders =
                listOf(
                  FolderSizeInfo(
                    name = "Documents",
                    relativePath = "Documents",
                    absolutePath = "/storage/Documents",
                    totalBytes = 1536L,
                    directBytes = 1536L,
                    fileCount = 3,
                    subfolderCount = 1,
                    fractionOfRoot = 0.75f,
                  )
                ),
            ),
          onBack = {},
          onRescan = {},
          onOpenFolder = {},
        )
      }
    }
    composeTestRule.onNodeWithTag("analyzer_summary_card").assertIsDisplayed()
    composeTestRule.onNodeWithTag("analyzer_folder_Documents").assertIsDisplayed()
    composeTestRule.onNodeWithText("75%").assertIsDisplayed()
  }

  @Test
  fun abLoopControlBarDisplaysStateAndTriggersClear() {
    var clearedCalled = false
    composeTestRule.setContent {
      KronoFilesTheme {
        AbLoopControlBar(
          abLoop = AbLoopState(pointAMs = 10_000L, pointBMs = 25_000L, enabled = true),
          onSetA = {},
          onSetB = {},
          onToggleLoop = {},
          onClear = { clearedCalled = true },
          testTagPrefix = "testplayer",
        )
      }
    }
    composeTestRule.onNodeWithTag("testplayer_ab_set_a").assertIsDisplayed()
    composeTestRule.onNodeWithTag("testplayer_ab_set_b").assertIsDisplayed()
    composeTestRule.onNodeWithTag("testplayer_ab_toggle").assertIsDisplayed()
    composeTestRule.onNodeWithTag("testplayer_ab_clear").performClick()
    assertTrue(clearedCalled)
  }

  @Test
  fun wifiTransferScreenDisplaysLiveServerUrlSharedFilesAndEvents() {
    composeTestRule.setContent {
      KronoFilesTheme {
        WifiTransferScreen(
          state =
            WifiTransferUiState(
              isRunning = true,
              serverUrl = "http://192.168.1.42:8765",
              hostIp = "192.168.1.42",
              port = 8765,
              sharedItems =
                listOf(
                  WifiSharedItem(
                    id = "1",
                    name = "notes.txt",
                    absolutePath = "/tmp/notes.txt",
                    relativePath = "notes.txt",
                    sizeBytes = 128L,
                    extension = "txt",
                  )
                ),
              events =
                listOf(
                  WifiTransferEvent(
                    id = 1L,
                    direction = "UPLOAD",
                    fileName = "received.pdf",
                    sizeBytes = 4096L,
                  )
                ),
            ),
          availableFiles = emptyList(),
          onBack = {},
          onStartServer = {},
          onStopServer = {},
          onAddFilesToShare = {},
          onRemoveSharedFile = {},
          onClearSharedFiles = {},
          onClearEvents = {},
          onCopiedUrl = {},
        )
      }
    }
    composeTestRule.onNodeWithTag("wifi_server_url_text").assertIsDisplayed()
    composeTestRule.onNodeWithTag("wifi_transfer_list").performScrollToNode(hasTestTag("wifi_shared_notes.txt"))
    composeTestRule.onNodeWithTag("wifi_shared_notes.txt").assertIsDisplayed()
    composeTestRule.onNodeWithTag("wifi_transfer_list").performScrollToNode(hasTestTag("wifi_event_1"))
    composeTestRule.onNodeWithTag("wifi_event_1").assertIsDisplayed()
  }

  @Test
  fun fileTagNoteEditorDialogSelectsPresetAndSaves() {
    var savedTag: String? = null
    var savedNote: String? = null
    val item =
      KronoFileItem(
        id = "doc_1",
        name = "invoice.pdf",
        absolutePath = "/tmp/invoice.pdf",
        relativePath = "invoice.pdf",
        parentRelativePath = "",
        isDirectory = false,
        sizeBytes = 1024L,
        lastModifiedMs = 1_700_000_000_000L,
        extension = "pdf",
        kind = FileKind.PDF,
      )
    composeTestRule.setContent {
      KronoFilesTheme {
        FileTagNoteEditorDialog(
          targets = listOf(item),
          existingTagNote = null,
          onSave = { tag, note ->
            savedTag = tag
            savedNote = note
          },
          onClear = {},
          onDismiss = {},
        )
      }
    }
    composeTestRule.onNodeWithTag("tag_preset_work").performClick()
    composeTestRule.onNodeWithTag("tag_note_save").performClick()
    assertEquals("#Work", savedTag)
    assertEquals("", savedNote)
  }
}
