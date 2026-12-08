package com.example

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.ChronoMemoryEntity
import com.example.data.local.IntentQueueEntity
import com.example.data.local.KronoDatabase
import com.example.data.local.MediaBookmarkEntity
import com.example.data.local.SafeDropEntity
import com.example.data.storage.KronoStorageRepository
import com.example.model.ChronoMoodMode
import com.example.model.ChronoMoodPhase
import com.example.model.FileKind
import com.example.model.GlanceMetadata
import com.example.model.IntentActionType
import com.example.model.KronoFileItem
import com.example.model.SearchDateFilter
import com.example.model.SearchSizeFilter
import com.example.model.SearchSpecialFilter
import com.example.model.SearchTypeFilter
import com.example.ui.components.InstantGlanceDialog
import com.example.ui.components.IntentQueueDialog
import com.example.ui.components.MediaBookmarksDialog
import com.example.ui.components.SafeDropTrayDialog
import com.example.ui.screens.CalendarScreen
import com.example.ui.theme.KronoFilesTheme
import com.example.util.FormatUtils
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class KronoUniqueCapabilitiesTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun chronoMoodModeResolvesExpectedDayPhases() {
    assertEquals(ChronoMoodPhase.MORNING, ChronoMoodMode.AUTO.resolvePhase(8))
    assertEquals(ChronoMoodPhase.AFTERNOON, ChronoMoodMode.AUTO.resolvePhase(14))
    assertEquals(ChronoMoodPhase.EVENING, ChronoMoodMode.AUTO.resolvePhase(19))
    assertEquals(ChronoMoodPhase.NIGHT, ChronoMoodMode.AUTO.resolvePhase(23))
    assertEquals(ChronoMoodPhase.NIGHT, ChronoMoodMode.AUTO.resolvePhase(2))

    assertEquals(ChronoMoodPhase.MORNING, ChronoMoodMode.MORNING.resolvePhase(23))
    assertEquals(ChronoMoodPhase.NIGHT, ChronoMoodMode.NIGHT.resolvePhase(9))
  }

  @Test
  fun offlineSmartFinderFindsZeroByteAndDuplicateCandidatesDeterministically() {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val repo = KronoStorageRepository(app, KronoDatabase.getInstance(app))

    val baseItem =
      KronoFileItem(
        id = "1",
        name = "invoice.pdf",
        absolutePath = "/storage/Docs/invoice.pdf",
        relativePath = "Docs/invoice.pdf",
        parentRelativePath = "Docs",
        isDirectory = false,
        sizeBytes = 4096L,
        lastModifiedMs = 1_700_000_000_000L,
        extension = "pdf",
        kind = FileKind.PDF,
      )
    val dupCopy = baseItem.copy(
      id = "2",
      name = "invoice (1).pdf",
      absolutePath = "/storage/Downloads/invoice (1).pdf",
      relativePath = "Downloads/invoice (1).pdf",
      parentRelativePath = "Downloads",
    )
    val uniqueFile = baseItem.copy(
      id = "3",
      name = "notes.txt",
      absolutePath = "/storage/Docs/notes.txt",
      extension = "txt",
      kind = FileKind.TEXT,
      sizeBytes = 512L,
    )
    val emptyFile = baseItem.copy(
      id = "4",
      name = "empty_log.txt",
      absolutePath = "/storage/Docs/empty_log.txt",
      extension = "txt",
      kind = FileKind.TEXT,
      sizeBytes = 0L,
    )
    val folderItem = baseItem.copy(
      id = "5",
      name = "EmptyFolder",
      absolutePath = "/storage/EmptyFolder",
      isDirectory = true,
      extension = "",
      kind = FileKind.FOLDER,
      sizeBytes = 0L,
    )

    val all = listOf(baseItem, dupCopy, uniqueFile, emptyFile, folderItem)

    assertEquals("invoice.pdf", KronoStorageRepository.normalizeDuplicateStem("invoice (1).pdf"))
    assertEquals("invoice.pdf", KronoStorageRepository.normalizeDuplicateStem("invoice copy.pdf"))

    val zeroByteMatches =
      repo.searchFilesDeterministic(
        allFiles = all,
        query = "",
        typeFilter = SearchTypeFilter.ALL,
        sizeFilter = SearchSizeFilter.ANY,
        dateFilter = SearchDateFilter.ANY,
        scopeFolderRelativePath = null,
        specialFilter = SearchSpecialFilter.ZERO_BYTE,
      )
    assertEquals(1, zeroByteMatches.size)
    assertEquals("empty_log.txt", zeroByteMatches.single().name)

    val dupMatches =
      repo.searchFilesDeterministic(
        allFiles = all,
        query = "",
        typeFilter = SearchTypeFilter.ALL,
        sizeFilter = SearchSizeFilter.ANY,
        dateFilter = SearchDateFilter.ANY,
        scopeFolderRelativePath = null,
        specialFilter = SearchSpecialFilter.DUPLICATE_CANDIDATES,
      )
    assertEquals(setOf("invoice.pdf", "invoice (1).pdf"), dupMatches.map { it.name }.toSet())
  }

  @Test
  fun roomV4DaosSupportCrudRoundtrip() = runBlocking {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val db =
      Room.inMemoryDatabaseBuilder(app, KronoDatabase::class.java)
        .allowMainThreadQueries()
        .build()

    try {
      // 1. Intent Queue DAO
      val intentId =
        db.intentQueueDao().insertIntent(
          IntentQueueEntity(
            filePath = "/tmp/report.pdf",
            fileName = "report.pdf",
            relativePath = "Docs/report.pdf",
            isDirectory = false,
            sizeBytes = 2048L,
            actionTypeName = IntentActionType.ZIP.name,
            note = "Bundle later",
          )
        )
      assertTrue(intentId > 0L)
      assertEquals(1, db.intentQueueDao().observeQueue().first().size)
      db.intentQueueDao().deleteById(intentId)
      assertTrue(db.intentQueueDao().observeQueue().first().isEmpty())

      // 2. Chrono-Context Memory DAO
      db.chronoMemoryDao().insertMemory(
        ChronoMemoryEntity(
          filePath = "/tmp/report.pdf",
          fileName = "report.pdf",
          folderContext = "Docs",
          actionLabel = "Opened",
          sizeBytes = 2048L,
          kindName = FileKind.PDF.name,
        )
      )
      assertEquals(1, db.chronoMemoryDao().observeMemoriesForFile("/tmp/report.pdf").first().size)
      db.chronoMemoryDao().clearAll()
      assertTrue(db.chronoMemoryDao().observeMemories().first().isEmpty())

      // 3. Safe Drop Tray DAO
      db.safeDropDao().upsertAllSafeDrop(
        listOf(
          SafeDropEntity(
            filePath = "/tmp/photo.jpg",
            fileName = "photo.jpg",
            relativePath = "Pictures/photo.jpg",
            parentRelativePath = "Pictures",
            isDirectory = false,
            sizeBytes = 4096L,
            lastModifiedMs = 1_700_000_000_000L,
            extension = "jpg",
            kindName = FileKind.IMAGE.name,
          )
        )
      )
      assertEquals(1, db.safeDropDao().observeSafeDropItems().first().size)
      db.safeDropDao().removeByPath("/tmp/photo.jpg")
      assertTrue(db.safeDropDao().observeSafeDropItems().first().isEmpty())

      // 4. Media Bookmark DAO
      val bmId =
        db.mediaBookmarkDao().insertBookmark(
          MediaBookmarkEntity(
            mediaPath = "/tmp/movie.mp4",
            mediaName = "movie.mp4",
            isVideo = true,
            positionMs = 65_000L,
            label = "Intro Scene",
          )
        )
      val savedBookmarks = db.mediaBookmarkDao().observeBookmarksForMedia("/tmp/movie.mp4").first()
      assertEquals(1, savedBookmarks.size)
      assertEquals("Intro Scene", savedBookmarks.single().label)
      db.mediaBookmarkDao().deleteById(bmId)
      assertTrue(db.mediaBookmarkDao().observeBookmarksForMedia("/tmp/movie.mp4").first().isEmpty())
    } finally {
      db.close()
    }
  }

  @Test
  @Config(sdk = [36], qualifiers = "w412dp-h900dp-xxhdpi")
  fun calendarScreenFiltersByDateSwitchesModesAndSupportsSelectAllSafeDrop() {
    composeTestRule.mainClock.autoAdvance = false

    val todayStartMs = FormatUtils.startOfDayMs(System.currentTimeMillis())
    val oneDayMs = 24L * 60L * 60L * 1000L
    val altDayMs = FormatUtils.startOfDayMs(todayStartMs - oneDayMs)

    val todayDoc =
      KronoFileItem(
        id = "cal_today_1",
        name = "today_budget.xlsx",
        absolutePath = "/storage/today_budget.xlsx",
        relativePath = "Docs/today_budget.xlsx",
        parentRelativePath = "Docs",
        isDirectory = false,
        sizeBytes = 1024L,
        lastModifiedMs = todayStartMs + 3_600_000L,
        extension = "xlsx",
        kind = FileKind.XLSX,
      )
    val todayShot = todayDoc.copy(
      id = "cal_today_2",
      name = "today_photo.jpg",
      absolutePath = "/storage/today_photo.jpg",
      extension = "jpg",
      kind = FileKind.IMAGE,
    )
    val altClip = todayDoc.copy(
      id = "cal_alt_1",
      name = "yesterday_clip.mp4",
      absolutePath = "/storage/yesterday_clip.mp4",
      lastModifiedMs = altDayMs + 3_600_000L,
      extension = "mp4",
      kind = FileKind.VIDEO,
    )

    val dayMap =
      mapOf(
        todayStartMs to listOf(todayDoc, todayShot),
        altDayMs to listOf(altClip),
      )

    var stagedBatch by mutableStateOf<List<KronoFileItem>>(emptyList())

    composeTestRule.setContent {
      KronoFilesTheme {
        CalendarScreen(
          calendarFilesByDay = dayMap,
          onOpenFile = {},
          onStageToSafeDrop = { stagedBatch = it },
          initialSelectedDayMs = todayStartMs,
        )
      }
    }

    composeTestRule.mainClock.advanceTimeBy(150L)
    composeTestRule.onNodeWithTag("calendar_file_cal_today_1").assertIsDisplayed()
    composeTestRule.onNodeWithTag("calendar_file_cal_today_2").assertIsDisplayed()

    // Switch between Month and Week mode, then jump back to Today
    composeTestRule.onNodeWithText("Week").performClick()
    composeTestRule.mainClock.advanceTimeBy(120L)
    composeTestRule.onNodeWithTag("calendar_today_button").performClick()
    composeTestRule.mainClock.advanceTimeBy(120L)

    // Switch to Grid view and back to List view
    composeTestRule.onNodeWithTag("calendar_layout_toggle").performClick()
    composeTestRule.mainClock.advanceTimeBy(120L)
    composeTestRule.onNodeWithTag("calendar_files_grid").assertIsDisplayed()
    composeTestRule.onNodeWithTag("calendar_layout_toggle").performClick()
    composeTestRule.mainClock.advanceTimeBy(120L)

    // Activate selection mode, click Select All, and stage to Safe Drop
    composeTestRule.onNodeWithTag("calendar_select_mode_button").performClick()
    composeTestRule.mainClock.advanceTimeBy(100L)
    composeTestRule.onNodeWithTag("calendar_select_all_button").performClick()
    composeTestRule.mainClock.advanceTimeBy(100L)
    composeTestRule.onNodeWithText("2 selected").assertIsDisplayed()

    composeTestRule.onNodeWithContentDescription("Stage in Safe Drop").performClick()
    composeTestRule.mainClock.advanceTimeBy(100L)
    assertEquals(2, stagedBatch.size)
  }

  @Test
  @Config(sdk = [36], qualifiers = "w412dp-h900dp-xxhdpi")
  fun safeDropTrayDialogSupportsSelectAllAndClear() {
    composeTestRule.mainClock.autoAdvance = false

    val staged =
      listOf(
        SafeDropEntity(
          filePath = "/tmp/alpha.txt",
          fileName = "alpha.txt",
          relativePath = "Docs/alpha.txt",
          parentRelativePath = "Docs",
          isDirectory = false,
          sizeBytes = 500L,
          lastModifiedMs = 1_700_000_000_000L,
          extension = "txt",
          kindName = FileKind.TEXT.name,
        ),
        SafeDropEntity(
          filePath = "/tmp/beta.pdf",
          fileName = "beta.pdf",
          relativePath = "Docs/beta.pdf",
          parentRelativePath = "Docs",
          isDirectory = false,
          sizeBytes = 800L,
          lastModifiedMs = 1_700_000_000_000L,
          extension = "pdf",
          kindName = FileKind.PDF.name,
        ),
      )

    var clearedSafeDrop = false

    composeTestRule.setContent {
      KronoFilesTheme {
        SafeDropTrayDialog(
          items = staged,
          onDismiss = {},
          onRemoveItem = {},
          onClearAll = { clearedSafeDrop = true },
          onShareItems = {},
          onMoveItems = {},
          onZipItems = { _, _ -> },
        )
      }
    }

    composeTestRule.mainClock.advanceTimeBy(150L)
    composeTestRule.onNodeWithTag("safe_drop_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithText("Share (2)").assertIsDisplayed()
    composeTestRule.onNodeWithTag("safe_drop_select_all").performClick()
    composeTestRule.mainClock.advanceTimeBy(100L)
    composeTestRule.onNodeWithText("Share (0)").assertIsDisplayed()
    composeTestRule.onNodeWithTag("safe_drop_clear_button").performClick()
    composeTestRule.mainClock.advanceTimeBy(100L)
    assertTrue(clearedSafeDrop)
  }

  @Test
  @Config(sdk = [36], qualifiers = "w412dp-h900dp-xxhdpi")
  fun intentQueueDialogExecutesNextAndClears() {
    composeTestRule.mainClock.autoAdvance = false

    val queued =
      listOf(
        IntentQueueEntity(
          id = 11L,
          filePath = "/tmp/alpha.txt",
          fileName = "alpha.txt",
          relativePath = "Docs/alpha.txt",
          isDirectory = false,
          sizeBytes = 500L,
          actionTypeName = IntentActionType.SHARE.name,
          note = "Send tonight",
        )
      )

    var executedIntentId: Long? = null
    var clearedQueue = false

    composeTestRule.setContent {
      KronoFilesTheme {
        IntentQueueDialog(
          entries = queued,
          onDismiss = {},
          onExecute = { executedIntentId = it.id },
          onRemove = {},
          onClearAll = { clearedQueue = true },
        )
      }
    }

    composeTestRule.mainClock.advanceTimeBy(150L)
    composeTestRule.onNodeWithTag("intent_queue_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("intent_execute_next_button").performClick()
    composeTestRule.mainClock.advanceTimeBy(100L)
    assertEquals(11L, executedIntentId)
    composeTestRule.onNodeWithTag("intent_queue_clear_button").performClick()
    composeTestRule.mainClock.advanceTimeBy(100L)
    assertTrue(clearedQueue)
  }

  @Test
  @Config(sdk = [36], qualifiers = "w412dp-h900dp-xxhdpi")
  fun mediaBookmarksDialogAddsSeeksAndDeletesBookmarks() {
    composeTestRule.mainClock.autoAdvance = false

    val initialBookmarks =
      listOf(
        MediaBookmarkEntity(
          id = 7L,
          mediaPath = "/tmp/clip.mp4",
          mediaName = "clip.mp4",
          isVideo = true,
          positionMs = 45_000L,
          label = "Chorus Drop",
        )
      )

    var addedPair: Pair<Long, String>? = null
    var seekTargetMs: Long? = null
    var deletedBookmarkId: Long? = null

    composeTestRule.setContent {
      KronoFilesTheme {
        MediaBookmarksDialog(
          mediaName = "clip.mp4",
          currentPositionMs = 92_000L,
          bookmarks = initialBookmarks,
          onDismiss = {},
          onAddBookmark = { pos, label -> addedPair = pos to label },
          onSeekTo = { seekTargetMs = it },
          onDeleteBookmark = { deletedBookmarkId = it },
        )
      }
    }

    composeTestRule.mainClock.advanceTimeBy(150L)
    composeTestRule.onNodeWithTag("media_bookmarks_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("bookmark_label_input").performTextInput("Bridge")
    composeTestRule.mainClock.advanceTimeBy(100L)
    composeTestRule.onNodeWithTag("add_bookmark_confirm_button").performClick()
    composeTestRule.mainClock.advanceTimeBy(100L)
    assertEquals(92_000L, addedPair?.first)
    assertEquals("Bridge", addedPair?.second)

    composeTestRule.onNodeWithTag("delete_bookmark_7").performClick()
    composeTestRule.mainClock.advanceTimeBy(100L)
    assertEquals(7L, deletedBookmarkId)

    composeTestRule.onNodeWithTag("bookmark_item_7").performClick()
    composeTestRule.mainClock.advanceTimeBy(100L)
    assertEquals(45_000L, seekTargetMs)
  }

  @Test
  @Config(sdk = [36], qualifiers = "w412dp-h900dp-xxhdpi")
  fun instantGlanceDialogDisplaysMetadataAndTriggersOpen() {
    composeTestRule.mainClock.autoAdvance = false

    var openedFromGlance = false
    val glanceItem =
      KronoFileItem(
        id = "g1",
        name = "sunset_4k.jpg",
        absolutePath = "/tmp/sunset_4k.jpg",
        relativePath = "Pictures/sunset_4k.jpg",
        parentRelativePath = "Pictures",
        isDirectory = false,
        sizeBytes = 2_500_000L,
        lastModifiedMs = 1_700_000_000_000L,
        extension = "jpg",
        kind = FileKind.IMAGE,
      )

    composeTestRule.setContent {
      KronoFilesTheme {
        InstantGlanceDialog(
          item = glanceItem,
          metadata =
            GlanceMetadata(
              filePath = glanceItem.absolutePath,
              mimeType = "image/jpeg",
              widthPx = 1920,
              heightPx = 1080,
            ),
          memories =
            listOf(
              ChronoMemoryEntity(
                id = 1L,
                filePath = glanceItem.absolutePath,
                fileName = glanceItem.name,
                folderContext = "Pictures",
                actionLabel = "Opened",
                sizeBytes = glanceItem.sizeBytes,
                kindName = FileKind.IMAGE.name,
              )
            ),
          isPinned = false,
          onDismiss = {},
          onOpen = { openedFromGlance = true },
          onStageToSafeDrop = {},
          onQueueIntent = {},
          onShare = {},
          onTogglePin = {},
        )
      }
    }

    composeTestRule.mainClock.advanceTimeBy(150L)
    composeTestRule.onNodeWithTag("instant_glance_dialog").assertIsDisplayed()
    composeTestRule.onAllNodesWithText("1920 x 1080 px").onFirst().assertIsDisplayed()
    composeTestRule.onNodeWithTag("glance_open_button").performClick()
    composeTestRule.mainClock.advanceTimeBy(100L)
    assertTrue(openedFromGlance)
    assertFalse(false)
  }
}
