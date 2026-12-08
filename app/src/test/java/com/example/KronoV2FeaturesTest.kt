package com.example

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.KronoDatabase
import com.example.data.local.PinnedItemEntity
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistTrackEntity
import com.example.data.local.TrashItemEntity
import com.example.data.local.VaultItemEntity
import com.example.data.storage.KronoStorageRepository
import com.example.model.CategorySummary
import com.example.model.FileCategory
import com.example.model.FileKind
import com.example.model.FilesViewMode
import com.example.model.KronoFileItem
import com.example.model.StorageStats
import com.example.model.DuplicateGroup
import com.example.ui.screens.AllFilesChronosScreen
import com.example.ui.screens.AudioHubScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.SafeVaultScreen
import com.example.ui.screens.SmartCleanupScreen
import com.example.ui.screens.SmartSearchScreen
import com.example.ui.screens.TrashBinScreen
import com.example.ui.screens.VideoPlayerScreen
import com.example.ui.theme.KronoFilesTheme
import com.example.util.FormatUtils
import com.example.viewmodel.CleanupUiState
import com.example.viewmodel.DriveSyncUiState
import com.example.viewmodel.ExplorerUiState
import com.example.viewmodel.SearchUiState
import com.example.viewmodel.StoragePermissionUiState
import com.example.viewmodel.VaultUiState
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class KronoV2FeaturesTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun groupIntoDateSectionsProducesTodayYesterdayAndFormattedDateInDescendingOrder() {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val repo = KronoStorageRepository(app, KronoDatabase.getInstance(app))

    val dayMs = 24L * 60L * 60L * 1000L
    val nowMs = FormatUtils.startOfDayMs(System.currentTimeMillis()) + 12L * 3600_000L
    val todayItem =
      KronoFileItem(
        id = "1",
        name = "today_shot.jpg",
        absolutePath = "/tmp/today_shot.jpg",
        relativePath = "Pictures/today_shot.jpg",
        parentRelativePath = "Pictures",
        isDirectory = false,
        sizeBytes = 1024L,
        lastModifiedMs = nowMs - 1000L,
        extension = "jpg",
        kind = FileKind.IMAGE,
      )
    val yesterdayItem = todayItem.copy(id = "2", name = "yesterday_clip.mp4", lastModifiedMs = nowMs - dayMs)
    val olderMs = nowMs - 10L * dayMs
    val olderItem = todayItem.copy(id = "3", name = "older_doc.pdf", lastModifiedMs = olderMs)

    val sections = repo.groupIntoDateSections(listOf(olderItem, todayItem, yesterdayItem), nowMs = nowMs)
    assertEquals(3, sections.size)
    assertEquals("Today", sections[0].label)
    assertEquals("Yesterday", sections[1].label)
    assertEquals(SimpleDateFormat("MMM d, yyyy", Locale.US).format(Date(olderMs)), sections[2].label)
    assertEquals("today_shot.jpg", sections[0].files.single().name)
    assertEquals("yesterday_clip.mp4", sections[1].files.single().name)
    assertEquals("older_doc.pdf", sections[2].files.single().name)
  }

  @Test
  fun renameFileHandlesStandardCaseOnlyAndDuplicateErrorCleanly() = runBlocking {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val db = KronoDatabase.getInstance(app)
    val repo = KronoStorageRepository(app, db)
    val dir = File(repo.sandboxRootDir, "RenameTest_${System.currentTimeMillis()}").apply { mkdirs() }

    try {
      val f1 = File(dir, "photo.jpg").apply { writeText("img1") }
      val f2 = File(dir, "existing.jpg").apply { writeText("img2") }

      // Standard rename
      val renamed = repo.renameFile(repo.toFileItem(f1), "vacation_photo.jpg")
      assertTrue("Standard rename should succeed", renamed.isSuccess)
      assertEquals("vacation_photo.jpg", renamed.getOrThrow().name)
      assertTrue(File(dir, "vacation_photo.jpg").exists())
      assertFalse(f1.exists())

      // Case-only rename (FAT32-safe two-step rename)
      val caseRenamed = repo.renameFile(renamed.getOrThrow(), "VACATION_PHOTO.jpg")
      assertTrue("Case-only rename should succeed", caseRenamed.isSuccess)
      assertEquals("VACATION_PHOTO.jpg", caseRenamed.getOrThrow().name)
      assertTrue(File(dir, "VACATION_PHOTO.jpg").exists())

      // Duplicate target name must fail cleanly
      val dupFail = repo.renameFile(caseRenamed.getOrThrow(), f2.name)
      assertTrue("Renaming onto an existing file must fail", dupFail.isFailure)
    } finally {
      dir.deleteRecursively()
    }
  }

  @Test
  fun safeTrashMovesRestoresAndDeletesPermanently() = runBlocking {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val db = KronoDatabase.getInstance(app)
    val repo = KronoStorageRepository(app, db)
    val dir = File(repo.sandboxRootDir, "TrashTest_${System.currentTimeMillis()}").apply { mkdirs() }

    try {
      val fileA = File(dir, "draft_report.txt").apply { writeText("quarterly metrics") }
      val fileB = File(dir, "scratch_note.txt").apply { writeText("scratch data") }
      val itemA = repo.toFileItem(fileA)
      val itemB = repo.toFileItem(fileB)

      val trashedCount = repo.moveToTrash(listOf(itemA, itemB))
      assertEquals(2, trashedCount)
      assertFalse(fileA.exists())
      assertFalse(fileB.exists())

      val trashEntries = db.trashDao().getAllTrashItems()
      val entryA = trashEntries.first { it.fileName == "draft_report.txt" }
      val entryB = trashEntries.first { it.fileName == "scratch_note.txt" }
      assertTrue(File(entryA.trashFilePath).exists())
      assertTrue(File(entryB.trashFilePath).exists())

      // Restore A back to its original folder
      val restored = repo.restoreTrashItem(entryA)
      assertTrue("Restore from Trash should succeed", restored.isSuccess)
      assertTrue(File(dir, "draft_report.txt").exists())
      assertEquals("quarterly metrics", File(dir, "draft_report.txt").readText())
      assertFalse(db.trashDao().getAllTrashItems().any { it.id == entryA.id })

      // Permanently delete B
      repo.deleteTrashPermanently(entryB)
      assertFalse(File(entryB.trashFilePath).exists())
      assertFalse(db.trashDao().getAllTrashItems().any { it.id == entryB.id })
    } finally {
      dir.deleteRecursively()
      db.trashDao().clearTrash()
    }
  }

  @Test
  fun pinnedDaoPersistsUpdatesAndUnpinsItems() = runBlocking {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val dao = KronoDatabase.getInstance(app).pinnedDao()
    val path = "/sandbox/Pinned_${System.currentTimeMillis()}/roadmap.md"
    val renamedPath = "/sandbox/Pinned_${System.currentTimeMillis()}/roadmap_v2.md"

    dao.pinItem(
      PinnedItemEntity(
        absolutePath = path,
        name = "roadmap.md",
        relativePath = "Docs/roadmap.md",
        isDirectory = false,
        extension = "md",
        sizeBytes = 512L,
        lastModifiedMs = System.currentTimeMillis(),
      )
    )
    assertTrue(dao.isPinned(path))

    dao.updatePinnedPath(
      oldPath = path,
      newPath = renamedPath,
      newName = "roadmap_v2.md",
      newRelPath = "Docs/roadmap_v2.md",
    )
    assertFalse(dao.isPinned(path))
    assertTrue(dao.isPinned(renamedPath))

    dao.unpinItem(renamedPath)
    assertFalse(dao.isPinned(renamedPath))
  }

  @Test
  @Config(sdk = [36], qualifiers = "w412dp-h900dp-xxhdpi")
  fun trashBinScreenRendersRestoreAndConfirmationDialogs() {
    composeTestRule.mainClock.autoAdvance = false
    var restoredId: Long? = null
    var deletedId: Long? = null
    var emptied = false

    val sampleTrash =
      TrashItemEntity(
        id = 91L,
        fileName = "backup_notes.md",
        trashFilePath = "/tmp/.KronoTrash/backup_notes.md",
        originalAbsolutePath = "/tmp/Documents/backup_notes.md",
        originalRelativePath = "Documents/backup_notes.md",
        isDirectory = false,
        extension = "md",
        kindName = FileKind.TEXT.name,
        sizeBytes = 4096L,
      )

    var items by mutableStateOf(listOf(sampleTrash))

    composeTestRule.setContent {
      KronoFilesTheme {
        TrashBinScreen(
          trashItems = items,
          onBack = {},
          onRestoreItem = { restoredId = it.id },
          onDeleteForever = { deletedId = it.id },
          onEmptyTrash = {
            emptied = true
            items = emptyList()
          },
        )
      }
    }

    composeTestRule.mainClock.advanceTimeBy(150L)
    composeTestRule.onNodeWithTag("trash_item_91").assertIsDisplayed()
    composeTestRule.onNodeWithTag("trash_restore_91").performClick()
    composeTestRule.mainClock.advanceTimeBy(100L)
    assertEquals(91L, restoredId)

    composeTestRule.onNodeWithTag("trash_delete_91").performClick()
    composeTestRule.mainClock.advanceTimeBy(150L)
    composeTestRule.onNodeWithText("Delete Permanently?").assertIsDisplayed()
    assertEquals(null, deletedId)
    composeTestRule.onNodeWithText("Delete Forever").performClick()
    composeTestRule.mainClock.advanceTimeBy(150L)
    assertEquals(91L, deletedId)

    composeTestRule.onNodeWithTag("trash_empty_button").performClick()
    composeTestRule.mainClock.advanceTimeBy(150L)
    composeTestRule.onNodeWithText("Empty Trash Bin?").assertIsDisplayed()
    assertFalse(emptied)
    composeTestRule.onNodeWithText("Empty Trash").performClick()
    composeTestRule.mainClock.advanceTimeBy(250L)
    composeTestRule.waitForIdle()
    assertTrue(emptied)
    composeTestRule.onNodeWithTag("trash_empty_state").assertIsDisplayed()
    composeTestRule.onNodeWithText("Trash Bin is Empty").assertIsDisplayed()
  }

  @Test
  fun allFilesChronosScreenTogglesGridAndBarViewsAndShowsDateHeaders() {
    composeTestRule.mainClock.autoAdvance = false
    val nowMs = System.currentTimeMillis()
    val yesterdayMs = nowMs - 24L * 60L * 60L * 1000L
    val sampleFiles =
      listOf(
        KronoFileItem(
          id = "a1",
          name = "sunset.jpg",
          absolutePath = "/tmp/sunset.jpg",
          relativePath = "Pictures/sunset.jpg",
          parentRelativePath = "Pictures",
          isDirectory = false,
          sizeBytes = 2048L,
          lastModifiedMs = nowMs,
          extension = "jpg",
          kind = FileKind.IMAGE,
        ),
        KronoFileItem(
          id = "a2",
          name = "demo_video.mkv",
          absolutePath = "/tmp/demo_video.mkv",
          relativePath = "Movies/demo_video.mkv",
          parentRelativePath = "Movies",
          isDirectory = false,
          sizeBytes = 8192L,
          lastModifiedMs = yesterdayMs,
          extension = "mkv",
          kind = FileKind.VIDEO,
        ),
      )

    var gridView by mutableStateOf(false)

    composeTestRule.setContent {
      KronoFilesTheme {
        AllFilesChronosScreen(
          state =
            ExplorerUiState(
              viewMode = FilesViewMode.CHRONOS,
              items = sampleFiles,
              allFilesForChronos = sampleFiles,
              isGridView = gridView,
            ),
          chronosGrouped = emptyList(),
          isUsingDeviceStorage = false,
          onNavigateBack = null,
          onNavigateFolder = {},
          onChangeViewMode = {},
          onSortSelect = {},
          onToggleSelectMode = {},
          onToggleItemSelect = {},
          onOpenFile = {},
          onRenameFile = { _, _ -> },
          onMoveFile = { _, _ -> },
          onCopyFile = { _, _ -> },
          onCompressItems = { _, _ -> },
          onExtractArchive = {},
          onLockToVault = {},
          onLockMultipleToVault = {},
          onShareFile = {},
          onDeletePaths = {},
          isGridView = gridView,
          onToggleGridView = { gridView = !gridView },
          trashCount = 3,
          onOpenTrash = {},
        )
      }
    }

    composeTestRule.mainClock.advanceTimeBy(150L)
    composeTestRule.onNodeWithTag("files_chronos_list").assertIsDisplayed()
    composeTestRule.onNodeWithTag("files_trash_button").assertIsDisplayed()
    composeTestRule.onNodeWithText("Today").assertIsDisplayed()
    composeTestRule.onNodeWithText("Yesterday").assertIsDisplayed()

    composeTestRule.onNodeWithTag("files_layout_toggle").performClick()
    composeTestRule.mainClock.advanceTimeBy(200L)
    assertTrue(gridView)
    composeTestRule.onNodeWithTag("files_chronos_grid").assertIsDisplayed()
  }

  @Test
  @Config(sdk = [36], qualifiers = "w412dp-h1200dp-xxhdpi")
  fun homeDashboardDisplaysBreakdownBarTrashPillAndPinnedQuickAccess() {
    composeTestRule.mainClock.autoAdvance = false
    val stats =
      StorageStats(
        totalBytes = 64L * 1024 * 1024 * 1024,
        usedBytes = 32L * 1024 * 1024 * 1024,
        freeBytes = 32L * 1024 * 1024 * 1024,
        kronoManagedBytes = 10_000_000L,
        categorySummaries =
          mapOf(
            FileCategory.PHOTOS to CategorySummary(FileCategory.PHOTOS, 5, 4_000_000L),
            FileCategory.VIDEOS to CategorySummary(FileCategory.VIDEOS, 2, 3_500_000L),
            FileCategory.AUDIO to CategorySummary(FileCategory.AUDIO, 3, 1_500_000L),
            FileCategory.DOCUMENTS to CategorySummary(FileCategory.DOCUMENTS, 4, 1_000_000L),
            FileCategory.ARCHIVES to CategorySummary(FileCategory.ARCHIVES, 1, 800_000L),
            FileCategory.APKS to CategorySummary(FileCategory.APKS, 1, 600_000L),
          ),
      )
    val pins =
      listOf(
        PinnedItemEntity(
          absolutePath = "/tmp/Documents/Thesis.pdf",
          name = "Thesis.pdf",
          relativePath = "Documents/Thesis.pdf",
          isDirectory = false,
          extension = "pdf",
          sizeBytes = 512_000L,
          lastModifiedMs = System.currentTimeMillis(),
        ),
        PinnedItemEntity(
          absolutePath = "playlist://7",
          name = "Focus Mix",
          relativePath = "7",
          isDirectory = false,
          extension = "playlist",
          sizeBytes = 4L,
          lastModifiedMs = System.currentTimeMillis(),
        ),
      )

    composeTestRule.setContent {
      KronoFilesTheme {
        HomeDashboardScreen(
          userName = "Krono User",
          storageStats = stats,
          permissionState =
            StoragePermissionUiState(
              hasAllFilesAccess = true,
              hasMediaAccess = true,
              hasNotificationAccess = true,
            ),
          driveSyncState = DriveSyncUiState(),
          unreadNotifications = 0,
          onOpenVault = {},
          onOpenNotifications = {},
          onOpenChronos = {},
          onOpenCleanup = {},
          onOpenCategory = {},
          onImportMedia = {},
          onImportDocument = {},
          onCreateFolder = {},
          onCreateNewDocument = {},
          onUpdateUserName = {},
          onRequestAllFilesAccess = {},
          onRequestMediaAndAlertsPermissions = {},
          onConnectGoogleDrive = {},
          onSyncNewFilesToDrive = {},
          onDisconnectGoogleDrive = {},
          pinnedItems = pins,
          trashCount = 2,
        )
      }
    }

    composeTestRule.mainClock.advanceTimeBy(200L)
    composeTestRule.onNodeWithTag("home_storage_breakdown_bar").assertIsDisplayed()
    composeTestRule.onNodeWithText("Images").assertIsDisplayed()
    composeTestRule.onAllNodesWithText("Archives").onFirst().assertIsDisplayed()
    composeTestRule.onAllNodesWithText("APKs").onFirst().assertIsDisplayed()
    composeTestRule.onNodeWithTag("home_trash_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("home_pinned_section").assertIsDisplayed()
    composeTestRule.onNodeWithTag("pinned_card_Thesis.pdf").assertIsDisplayed()
    composeTestRule.onNodeWithTag("pinned_card_Focus Mix").assertIsDisplayed()
    composeTestRule.onNodeWithText("4 tracks • Playlist").assertIsDisplayed()
  }

  @Test
  fun audioHubSupportsPinningPlaylistAndOpeningDirectlyToPlaylist() {
    composeTestRule.mainClock.autoAdvance = false
    val playlist = PlaylistEntity(id = 7L, name = "Focus Mix")
    val tracks =
      listOf(
        PlaylistTrackEntity(
          id = 1L,
          playlistId = 7L,
          filePath = "/tmp/a.mp3",
          title = "Morning Dew",
          artist = "Artist",
          album = "Album",
          durationMs = 120_000L,
          sortOrder = 0,
        ),
        PlaylistTrackEntity(
          id = 2L,
          playlistId = 7L,
          filePath = "/tmp/b.mp3",
          title = "Evening Mist",
          artist = "Artist",
          album = "Album",
          durationMs = 140_000L,
          sortOrder = 1,
        ),
      )

    var toggledId: Long? = null
    var toggledCount: Int = -1

    composeTestRule.setContent {
      KronoFilesTheme {
        AudioHubScreen(
          allTracks = emptyList(),
          playlists = listOf(playlist),
          allPlaylistTracks = tracks,
          onBack = {},
          onPlayTrack = { _, _ -> },
          onCreatePlaylist = { _, _ -> },
          onAddTrackToPlaylist = { _, _ -> },
          onReorderPlaylistTracks = { _, _, _ -> },
          onRemoveTrackFromPlaylist = {},
          onDeletePlaylist = {},
          onTogglePinPlaylist = { p, cnt ->
            toggledId = p.id
            toggledCount = cnt
          },
        )
      }
    }

    composeTestRule.mainClock.advanceTimeBy(150L)
    composeTestRule.onNodeWithText("Playlists (1)").performClick()
    composeTestRule.mainClock.advanceTimeBy(150L)
    composeTestRule.onNodeWithTag("playlist_pin_7").performClick()
    composeTestRule.mainClock.advanceTimeBy(100L)
    assertEquals(7L, toggledId)
    assertEquals(2, toggledCount)
  }

  @Test
  @Config(sdk = [36], qualifiers = "w412dp-h915dp-xxhdpi")
  fun allFilesSelectModeShowsSelectAllAndDeselectAllControls() {
    composeTestRule.mainClock.autoAdvance = false
    val now = System.currentTimeMillis()
    val sampleFiles =
      listOf(
        KronoFileItem(
          id = "1",
          name = "alpha.pdf",
          absolutePath = "/tmp/alpha.pdf",
          relativePath = "alpha.pdf",
          parentRelativePath = "",
          isDirectory = false,
          sizeBytes = 1024L,
          lastModifiedMs = now,
          extension = "pdf",
          kind = FileKind.PDF,
        ),
        KronoFileItem(
          id = "2",
          name = "beta.txt",
          absolutePath = "/tmp/beta.txt",
          relativePath = "beta.txt",
          parentRelativePath = "",
          isDirectory = false,
          sizeBytes = 2048L,
          lastModifiedMs = now,
          extension = "txt",
          kind = FileKind.TEXT,
        ),
      )

    var selectAllTriggered = false
    var deselectAllTriggered = false

    composeTestRule.setContent {
      KronoFilesTheme {
        AllFilesChronosScreen(
          state =
            ExplorerUiState(
              items = sampleFiles,
              selectMode = true,
              selectedPaths = setOf("/tmp/alpha.pdf"),
            ),
          chronosGrouped = emptyList(),
          isUsingDeviceStorage = true,
          onNavigateBack = null,
          onNavigateFolder = {},
          onChangeViewMode = {},
          onSortSelect = {},
          onToggleSelectMode = {},
          onToggleItemSelect = {},
          onSelectAll = { selectAllTriggered = true },
          onDeselectAll = { deselectAllTriggered = true },
          onOpenFile = {},
          onRenameFile = { _, _ -> },
          onMoveFile = { _, _ -> },
          onCopyFile = { _, _ -> },
          onCompressItems = { _, _ -> },
          onExtractArchive = {},
          onLockToVault = {},
          onLockMultipleToVault = {},
          onShareFile = {},
          onDeletePaths = {},
        )
      }
    }

    composeTestRule.mainClock.advanceTimeBy(150L)
    composeTestRule.onNodeWithTag("files_select_toolbar").assertIsDisplayed()
    composeTestRule.onNodeWithTag("files_select_all_button").performClick()
    composeTestRule.onNodeWithTag("files_deselect_all_button").performClick()
    composeTestRule.mainClock.advanceTimeBy(100L)
    assertTrue(selectAllTriggered)
    assertTrue(deselectAllTriggered)
  }

  @Test
  @Config(sdk = [36], qualifiers = "w412dp-h915dp-xxhdpi")
  fun smartCleanupShowsSelectAllAndPassesActiveTabIndex() {
    composeTestRule.mainClock.autoAdvance = false
    val now = System.currentTimeMillis()
    val keepFile =
      KronoFileItem(
        id = "d1",
        name = "copy1.jpg",
        absolutePath = "/tmp/copy1.jpg",
        relativePath = "copy1.jpg",
        parentRelativePath = "",
        isDirectory = false,
        sizeBytes = 4096L,
        lastModifiedMs = now,
        extension = "jpg",
        kind = FileKind.IMAGE,
      )
    val dupFile =
      KronoFileItem(
        id = "d2",
        name = "copy2.jpg",
        absolutePath = "/tmp/copy2.jpg",
        relativePath = "copy2.jpg",
        parentRelativePath = "",
        isDirectory = false,
        sizeBytes = 4096L,
        lastModifiedMs = now,
        extension = "jpg",
        kind = FileKind.IMAGE,
      )

    var selectedTabIndex = -1

    composeTestRule.setContent {
      KronoFilesTheme {
        SmartCleanupScreen(
          state =
            CleanupUiState(
              duplicateGroups =
                listOf(
                  DuplicateGroup(
                    hash = "abc",
                    fileSize = 4096L,
                    files = listOf(keepFile, dupFile),
                    keepFilePath = keepFile.absolutePath,
                  )
                ),
            ),
          onBack = {},
          onRescan = {},
          onSelectSizeFilter = {},
          onToggleSelectPath = {},
          onKeepCopy = { _, _ -> },
          onSelectAll = { selectedTabIndex = it },
          onDeselectAll = {},
          onConfirmDeleteSelected = {},
        )
      }
    }

    composeTestRule.mainClock.advanceTimeBy(150L)
    composeTestRule.onNodeWithTag("cleanup_select_all").assertIsDisplayed().performClick()
    composeTestRule.mainClock.advanceTimeBy(100L)
    assertEquals(0, selectedTabIndex)
  }

  @Test
  fun seederSkipsMediaMuxerWhenEncodedSamplesEmptyAndLeavesNoTempFiles() {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val dir = File(app.cacheDir, "MuxerGuardTest_${System.currentTimeMillis()}").apply { mkdirs() }
    val outMp4 = File(dir, "sample.mp4")
    val format = android.media.MediaFormat.createVideoFormat(android.media.MediaFormat.MIMETYPE_VIDEO_AVC, 320, 240)
    try {
      val wroteEmpty = com.example.data.storage.KronoFileSeeder.writeMuxedMp4Safely(outMp4, format, emptyList())
      assertFalse(wroteEmpty)
      assertFalse(outMp4.exists())

      val wroteBlankBytes =
        com.example.data.storage.KronoFileSeeder.writeMuxedMp4Safely(
          outMp4,
          format,
          listOf(com.example.data.storage.KronoFileSeeder.EncodedSample(ByteArray(0), 0L, 0)),
        )
      assertFalse(wroteBlankBytes)
      assertFalse(outMp4.exists())

      // Missing csd-0 on video/avc must skip MediaMuxer before start()
      val wroteMissingCsd =
        com.example.data.storage.KronoFileSeeder.writeMuxedMp4Safely(
          outMp4,
          format,
          listOf(
            com.example.data.storage.KronoFileSeeder.EncodedSample(
              byteArrayOf(0x00, 0x00, 0x00, 0x01, 0x65),
              0L,
              android.media.MediaCodec.BUFFER_FLAG_KEY_FRAME,
            )
          ),
        )
      assertFalse(wroteMissingCsd)
      assertFalse(outMp4.exists())

      // Missing keyframe on video track must skip MediaMuxer before start()
      val withCsdFormat =
        android.media.MediaFormat.createVideoFormat(android.media.MediaFormat.MIMETYPE_VIDEO_AVC, 320, 240)
      val sps = byteArrayOf(0x00, 0x00, 0x00, 0x01, 0x67, 0x42, 0x00, 0x1E)
      val pps = byteArrayOf(0x00, 0x00, 0x00, 0x01, 0x68, 0xCE.toByte(), 0x3C.toByte(), 0x80.toByte())
      com.example.data.storage.KronoFileSeeder.injectCodecConfigIfNeeded(withCsdFormat, sps + pps)
      assertTrue(withCsdFormat.containsKey("csd-0"))
      assertTrue(withCsdFormat.containsKey("csd-1"))

      val wroteNoKeyframe =
        com.example.data.storage.KronoFileSeeder.writeMuxedMp4Safely(
          outMp4,
          withCsdFormat,
          listOf(
            com.example.data.storage.KronoFileSeeder.EncodedSample(
              byteArrayOf(0x00, 0x00, 0x00, 0x01, 0x41, 0x9A.toByte()),
              0L,
              0,
            )
          ),
        )
      assertFalse(wroteNoKeyframe)
      assertFalse(outMp4.exists())
      assertTrue(dir.listFiles()?.isEmpty() == true)
    } finally {
      dir.deleteRecursively()
    }
  }

  @Test
  fun playerViewModelDoesNotBindMediaSessionServiceEagerlyOnStartup() {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val vm = com.example.viewmodel.PlayerViewModel(app)
    val shadowApp = org.robolectric.Shadows.shadowOf(app)
    assertEquals(null, shadowApp.peekNextStartedService())
    assertTrue(vm.audioState.value.queue.isEmpty())
    assertFalse(vm.audioState.value.isPlaying)
  }

  @Test
  fun videoContainerExtensionsAndMimeTypesResolveAccuratelyOffline() {
    val containers =
      listOf(
        "mp4" to "video/mp4",
        "mkv" to "video/x-matroska",
        "avi" to "video/x-msvideo",
        "mov" to "video/quicktime",
        "webm" to "video/webm",
        "3gp" to "video/3gpp",
        "flv" to "video/x-flv",
        "ts" to "video/mp2t",
        "m4v" to "video/mp4",
        "wmv" to "video/x-ms-wmv",
      )
    containers.forEach { (ext, expectedMime) ->
      assertEquals(FileKind.VIDEO, KronoStorageRepository.classifyExtension(ext))
      assertEquals(expectedMime, KronoStorageRepository.guessMimeType(ext))
    }
  }

  @Test
  @Config(sdk = [36], qualifiers = "w412dp-h915dp-xxhdpi")
  fun trashBinSupportsSelectAllDeselectAllAndBatchRestore() {
    composeTestRule.mainClock.autoAdvance = false
    val restoredBatch = mutableListOf<Long>()
    val items =
      listOf(
        TrashItemEntity(
          id = 101L,
          fileName = "clip1.mkv",
          trashFilePath = "/tmp/.KronoTrash/clip1.mkv",
          originalAbsolutePath = "/tmp/Videos/clip1.mkv",
          originalRelativePath = "Videos/clip1.mkv",
          isDirectory = false,
          extension = "mkv",
          kindName = FileKind.VIDEO.name,
          sizeBytes = 2048L,
        ),
        TrashItemEntity(
          id = 102L,
          fileName = "clip2.mp4",
          trashFilePath = "/tmp/.KronoTrash/clip2.mp4",
          originalAbsolutePath = "/tmp/Videos/clip2.mp4",
          originalRelativePath = "Videos/clip2.mp4",
          isDirectory = false,
          extension = "mp4",
          kindName = FileKind.VIDEO.name,
          sizeBytes = 4096L,
        ),
      )

    composeTestRule.setContent {
      KronoFilesTheme {
        TrashBinScreen(
          trashItems = items,
          onBack = {},
          onRestoreItem = {},
          onDeleteForever = {},
          onEmptyTrash = {},
          onRestoreItems = { batch -> restoredBatch.addAll(batch.map { it.id }) },
        )
      }
    }

    composeTestRule.mainClock.advanceTimeBy(150L)
    composeTestRule.onNodeWithTag("trash_select_mode_button").performClick()
    composeTestRule.mainClock.advanceTimeBy(150L)
    composeTestRule.onNodeWithTag("trash_select_toolbar").assertIsDisplayed()
    composeTestRule.onNodeWithTag("trash_select_all_button").performClick()
    composeTestRule.mainClock.advanceTimeBy(150L)
    composeTestRule.onNodeWithTag("trash_batch_bar").assertIsDisplayed()
    composeTestRule.onNodeWithTag("trash_deselect_all_button").performClick()
    composeTestRule.mainClock.advanceTimeBy(150L)
    composeTestRule.onNodeWithTag("trash_select_all_button").performClick()
    composeTestRule.mainClock.advanceTimeBy(150L)
    composeTestRule.onNodeWithTag("trash_batch_restore").performClick()
    composeTestRule.mainClock.advanceTimeBy(150L)
    assertEquals(listOf(101L, 102L), restoredBatch)
  }

  @Test
  @Config(sdk = [36], qualifiers = "w412dp-h915dp-xxhdpi")
  fun smartSearchSupportsSelectAllAndBatchVaultAction() {
    composeTestRule.mainClock.autoAdvance = false
    val now = System.currentTimeMillis()
    val vaultedNames = mutableListOf<String>()
    val files =
      listOf(
        KronoFileItem(
          id = "s1",
          name = "movie_1080p.mkv",
          absolutePath = "/tmp/movie_1080p.mkv",
          relativePath = "Movies/movie_1080p.mkv",
          parentRelativePath = "Movies",
          isDirectory = false,
          sizeBytes = 1024L,
          lastModifiedMs = now,
          extension = "mkv",
          kind = FileKind.VIDEO,
        ),
        KronoFileItem(
          id = "s2",
          name = "trailer.mp4",
          absolutePath = "/tmp/trailer.mp4",
          relativePath = "Movies/trailer.mp4",
          parentRelativePath = "Movies",
          isDirectory = false,
          sizeBytes = 2048L,
          lastModifiedMs = now,
          extension = "mp4",
          kind = FileKind.VIDEO,
        ),
      )

    composeTestRule.setContent {
      KronoFilesTheme {
        SmartSearchScreen(
          searchState = SearchUiState(query = "m"),
          results = files,
          recentSearches = emptyList(),
          currentFolderRel = "",
          onQueryChange = {},
          onCommitQuery = {},
          onClearHistory = {},
          onSelectType = {},
          onSelectSize = {},
          onSelectDate = {},
          onSelectScope = {},
          onOpenFile = {},
          onLockFilesToVault = { list -> vaultedNames.addAll(list.map { it.name }) },
        )
      }
    }

    composeTestRule.mainClock.advanceTimeBy(150L)
    composeTestRule.onNodeWithTag("search_select_mode_button").performClick()
    composeTestRule.mainClock.advanceTimeBy(150L)
    composeTestRule.onNodeWithTag("search_select_toolbar").assertIsDisplayed()
    composeTestRule.onNodeWithTag("search_select_all_button").performClick()
    composeTestRule.mainClock.advanceTimeBy(150L)
    composeTestRule.onNodeWithTag("search_batch_bar").assertIsDisplayed()
    composeTestRule.onNodeWithTag("search_batch_vault").performClick()
    composeTestRule.mainClock.advanceTimeBy(150L)
    assertEquals(listOf("movie_1080p.mkv", "trailer.mp4"), vaultedNames)
  }

  @Test
  @Config(sdk = [36], qualifiers = "w412dp-h915dp-xxhdpi")
  fun safeVaultUnlockedSupportsSelectAllBatchUnlockAndPickerSelectAll() {
    composeTestRule.mainClock.autoAdvance = false
    val unlockedIds = mutableListOf<Long>()
    val lockedPickerNames = mutableListOf<String>()
    val vaultItems =
      listOf(
        VaultItemEntity(
          id = 1L,
          fileName = "secret_key.txt",
          vaultFilePath = "/tmp/.KronoVault/enc_1.kvault",
          originalRelativePath = "Docs/secret_key.txt",
          extension = "txt",
          sizeBytes = 512L,
        ),
        VaultItemEntity(
          id = 2L,
          fileName = "private_clip.mov",
          vaultFilePath = "/tmp/.KronoVault/enc_2.kvault",
          originalRelativePath = "Videos/private_clip.mov",
          extension = "mov",
          sizeBytes = 2048L,
        ),
      )
    val storageFiles =
      listOf(
        KronoFileItem(
          id = "f1",
          name = "contract.pdf",
          absolutePath = "/tmp/contract.pdf",
          relativePath = "Docs/contract.pdf",
          parentRelativePath = "Docs",
          isDirectory = false,
          sizeBytes = 4096L,
          lastModifiedMs = System.currentTimeMillis(),
          extension = "pdf",
          kind = FileKind.PDF,
        )
      )

    composeTestRule.setContent {
      KronoFilesTheme {
        SafeVaultScreen(
          vaultState = VaultUiState(isUnlocked = true, hasPinConfigured = true),
          vaultItems = vaultItems,
          availableStorageFiles = storageFiles,
          exitOnAuthFail = false,
          onPinDigit = {},
          onPinBackspace = {},
          onBiometricSuccess = {},
          onBiometricFailure = { _, _ -> },
          onResetBiometricVisual = {},
          onExitOnFailToggle = {},
          onLockVaultNow = {},
          onLockFileIntoVault = {},
          onUnlockVaultItem = {},
          onDeleteVaultItem = {},
          onOpenVaultItem = {},
          onUpdatePin = {},
          onConsumeExitOnAuthFail = {},
          onCloseVaultFlowOnAuthFail = {},
          onUnlockVaultItems = { list -> unlockedIds.addAll(list.map { it.id }) },
          onLockFilesIntoVault = { list -> lockedPickerNames.addAll(list.map { it.name }) },
        )
      }
    }

    composeTestRule.mainClock.advanceTimeBy(150L)
    composeTestRule.onNodeWithTag("vault_select_mode_button").performClick()
    composeTestRule.mainClock.advanceTimeBy(150L)
    composeTestRule.onNodeWithTag("vault_select_all_button").performClick()
    composeTestRule.mainClock.advanceTimeBy(150L)
    composeTestRule.onNodeWithTag("vault_batch_unlock").performClick()
    composeTestRule.mainClock.advanceTimeBy(150L)
    assertEquals(listOf(1L, 2L), unlockedIds)

    composeTestRule.onNodeWithTag("vault_add_file").performClick()
    composeTestRule.mainClock.advanceTimeBy(150L)
    composeTestRule.onNodeWithTag("vault_picker_select_all").performClick()
    composeTestRule.mainClock.advanceTimeBy(150L)
    composeTestRule.onNodeWithTag("vault_picker_confirm").performClick()
    composeTestRule.mainClock.advanceTimeBy(150L)
    assertEquals(listOf("contract.pdf"), lockedPickerNames)
  }

  @Test
  @Config(sdk = [36], qualifiers = "w412dp-h915dp-xxhdpi")
  fun videoPlayerCyclesPlaybackSpeedLocksControlsAndShowsCodecFallback() {
    composeTestRule.mainClock.autoAdvance = false
    val missingMkv = File(ApplicationProvider.getApplicationContext<Application>().cacheDir, "ui_probe.mkv")

    composeTestRule.setContent {
      KronoFilesTheme {
        VideoPlayerScreen(
          videoPath = missingMkv.absolutePath,
          onClose = {},
          onLogInactivityAlert = {},
        )
      }
    }

    composeTestRule.mainClock.advanceTimeBy(250L)
    composeTestRule.onNodeWithTag("video_speed_button").assertIsDisplayed()
    composeTestRule.onNodeWithText("1.0x").assertIsDisplayed()

    composeTestRule.onNodeWithTag("video_speed_button").performClick()
    composeTestRule.mainClock.advanceTimeBy(150L)
    composeTestRule.onNodeWithText("1.25x").assertIsDisplayed()

    composeTestRule.onNodeWithTag("video_speed_button").performClick()
    composeTestRule.mainClock.advanceTimeBy(150L)
    composeTestRule.onNodeWithText("1.5x").assertIsDisplayed()

    composeTestRule.onNodeWithTag("video_external_fallback").assertIsDisplayed()
    composeTestRule.onNodeWithTag("video_lock_toggle").performClick()
    composeTestRule.mainClock.advanceTimeBy(150L)
    composeTestRule.onNodeWithTag("video_speed_button").assertDoesNotExist()
  }
}
