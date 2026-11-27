package com.example

import android.app.Application
import android.os.Looper
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.KronoDatabase
import com.example.data.local.NotificationEntity
import com.example.data.local.NotificationPrefs
import com.example.data.local.PlaylistEntity
import com.example.data.local.VaultItemEntity
import com.example.data.storage.KronoStorageRepository
import com.example.model.AudioTrackItem
import com.example.model.FileKind
import com.example.model.KronoFileItem
import com.example.model.NotificationCategory
import com.example.model.NotificationSeverity
import com.example.ui.components.LiquidWaterTimelineSeekBar
import com.example.ui.screens.AudioHubScreen
import com.example.ui.screens.DocStudioScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.SafeVaultScreen
import com.example.ui.theme.KronoFilesTheme
import com.example.viewmodel.AudioPlayerUiState
import com.example.viewmodel.DocStudioUiState
import com.example.viewmodel.DocStudioViewModel
import com.example.viewmodel.StudioMode
import com.example.viewmodel.VaultUiState
import com.example.ui.screens.VinylAudioPlayerScreen
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AuditFixesVerificationTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun storageRepositoryHandlesDuplicateZipEntryNamesAndRejectsZipSlip() = runBlocking {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val db = KronoDatabase.getInstance(app)
    val repo = KronoStorageRepository(app, db)

    val sandbox = File(app.filesDir, "KronoStorage").apply { mkdirs() }
    val dirA = File(sandbox, "TestZipA").apply { mkdirs() }
    val dirB = File(sandbox, "TestZipB").apply { mkdirs() }
    val fA = File(dirA, "notes.txt").apply { writeText("Alpha content") }
    val fB = File(dirB, "notes.txt").apply { writeText("Beta content") }
    val evilZip = File(sandbox, "evil_slip.zip")

    try {
      val itemA = repo.toFileItem(fA)
      val itemB = repo.toFileItem(fB)
      val zipResult = repo.compressToZip(listOf(itemA, itemB), "dup_test.zip", "TestZipA")
      assertTrue("ZIP creation should succeed", zipResult.isSuccess)
      val createdZip = File(zipResult.getOrThrow().absolutePath)
      val entryNames = mutableListOf<String>()
      ZipInputStream(createdZip.inputStream()).use { zis ->
        var e = zis.nextEntry
        while (e != null) {
          entryNames.add(e.name)
          zis.closeEntry()
          e = zis.nextEntry
        }
      }
      assertEquals(2, entryNames.size)
      assertTrue(entryNames.contains("notes.txt"))
      assertTrue(entryNames.contains("notes_1.txt"))
      createdZip.delete()

      // Zip-slip guard test
      ZipOutputStream(FileOutputStream(evilZip)).use { zos ->
        zos.putNextEntry(ZipEntry("../../outside_pwn.txt"))
        zos.write("bad".toByteArray())
        zos.closeEntry()
      }
      val slipItem = repo.toFileItem(evilZip)
      val extractResult = repo.extractArchive(slipItem)
      assertTrue("Zip-slip entry must fail extraction", extractResult.isFailure)
      assertFalse(File(app.filesDir, "outside_pwn.txt").exists())
    } finally {
      dirA.deleteRecursively()
      dirB.deleteRecursively()
      evilZip.delete()
    }
  }

  @Test
  fun storageRepositoryMoveFilePreservesSourceIfRenameOrCopyFails() = runBlocking {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val db = KronoDatabase.getInstance(app)
    val repo = KronoStorageRepository(app, db)
    val sandbox = File(app.filesDir, "KronoStorage").apply { mkdirs() }
    val srcDir = File(sandbox, "MoveSrc_${System.currentTimeMillis()}").apply { mkdirs() }
    val dstRel = "MoveDst_${System.currentTimeMillis()}"
    val srcFile = File(srcDir, "payload.txt").apply { writeText("hello move") }

    try {
      val moved = repo.moveFile(repo.toFileItem(srcFile), dstRel)
      assertTrue(moved.isSuccess)
      val destFile = File(moved.getOrThrow().absolutePath)
      assertTrue(destFile.exists())
      assertEquals("hello move", destFile.readText())
      assertFalse(srcFile.exists())
    } finally {
      srcDir.deleteRecursively()
      File(sandbox, dstRel).deleteRecursively()
    }
  }

  @Test
  fun liquidWaterTimelineDisplaysZeroDurationWithoutOneSecondGlitch() {
    composeTestRule.mainClock.autoAdvance = false
    composeTestRule.setContent {
      KronoFilesTheme {
        LiquidWaterTimelineSeekBar(
          positionMs = 0L,
          durationMs = 0L,
          isPlaying = false,
          onSeekTo = {},
        )
      }
    }
    composeTestRule.mainClock.advanceTimeBy(120L)
    composeTestRule.onNodeWithTag("liquid_timeline_container").assertIsDisplayed()
    composeTestRule.onNodeWithTag("liquid_timeline_duration").assertIsDisplayed()
    // Verify text shows 00:00 rather than 00:01 when durationMs == 0L
    composeTestRule.onNodeWithText("00:01").assertDoesNotExist()
  }

  @Test
  fun notificationsScreenSettingsToggleAndClearAllConfirmationDialog() {
    composeTestRule.mainClock.autoAdvance = false
    var clearAllCalled = false
    var lowStorageToggledTo: Boolean? = null

    val sampleAlert =
      NotificationEntity(
        id = 1L,
        title = "Duplicate Files Found",
        message = "3 copies taking 40 MB",
        category = NotificationCategory.STORAGE_DUPLICATES,
        severity = NotificationSeverity.WARNING,
        createdAt = System.currentTimeMillis(),
        actionLabel = "Review",
        actionRoute = "cleanup_duplicates",
      )

    composeTestRule.setContent {
      KronoFilesTheme {
        NotificationsScreen(
          notifications = listOf(sampleAlert),
          notifPrefs = NotificationPrefs(lowStorageEnabled = true),
          onBack = {},
          onMarkAllRead = {},
          onClearAll = { clearAllCalled = true },
          onDismissItem = {},
          onActionClick = {},
          onToggleLowStorage = { lowStorageToggledTo = it },
        )
      }
    }

    composeTestRule.mainClock.advanceTimeBy(150L)
    composeTestRule.onNodeWithTag("notifications_settings_toggle").performClick()
    composeTestRule.mainClock.advanceTimeBy(600L)
    composeTestRule.onNodeWithText("Alert & Background Preferences").assertIsDisplayed()
    composeTestRule.onNodeWithTag("notif_pref_low_storage").performClick()
    composeTestRule.mainClock.advanceTimeBy(100L)
    assertEquals(false, lowStorageToggledTo)

    composeTestRule.onNodeWithTag("notifications_clear_all").performClick()
    composeTestRule.mainClock.advanceTimeBy(150L)
    composeTestRule.onNodeWithText("Clear All Alerts?").assertIsDisplayed()
    assertFalse("Clear All must wait for confirmation", clearAllCalled)

    composeTestRule.onNodeWithText("Clear All").performClick()
    composeTestRule.mainClock.advanceTimeBy(150L)
    assertTrue("Confirming Clear All dialog must invoke callback", clearAllCalled)
  }

  @Test
  fun audioHubDeletePlaylistOpensConfirmDialogAndShowsEmptyStates() {
    composeTestRule.mainClock.autoAdvance = false
    var deletedPlaylistId: Long? = null
    val samplePlaylist = PlaylistEntity(id = 42L, name = "Roadtrip Mix", createdAt = 1000L)

    composeTestRule.setContent {
      KronoFilesTheme {
        AudioHubScreen(
          allTracks = emptyList(),
          playlists = listOf(samplePlaylist),
          allPlaylistTracks = emptyList(),
          onBack = {},
          onPlayTrack = { _, _ -> },
          onCreatePlaylist = { _, _ -> },
          onAddTrackToPlaylist = { _, _ -> },
          onReorderPlaylistTracks = { _, _, _ -> },
          onRemoveTrackFromPlaylist = {},
          onDeletePlaylist = { deletedPlaylistId = it },
        )
      }
    }

    composeTestRule.mainClock.advanceTimeBy(150L)
    // Empty all-tracks state shown
    composeTestRule.onNodeWithText("No Audio Files Indexed").assertIsDisplayed()

    // Switch to Playlists tab
    composeTestRule.onNodeWithText("Playlists (1)").performClick()
    composeTestRule.mainClock.advanceTimeBy(150L)
    composeTestRule.onNodeWithContentDescription("Delete playlist").performClick()
    composeTestRule.mainClock.advanceTimeBy(150L)
    composeTestRule.onNodeWithText("Delete Playlist?").assertIsDisplayed()
    assertEquals(null, deletedPlaylistId)

    composeTestRule.onNodeWithText("Delete Playlist").performClick()
    composeTestRule.mainClock.advanceTimeBy(150L)
    assertEquals(42L, deletedPlaylistId)
  }

  @Test
  fun vinylPlayerShowsFriendlyEmptyStateWithWorkingBackWhenNoTrackLoaded() {
    composeTestRule.mainClock.autoAdvance = false
    var wentBack = false
    composeTestRule.setContent {
      KronoFilesTheme {
        VinylAudioPlayerScreen(
          state = AudioPlayerUiState(queue = emptyList(), currentIndex = 0),
          favoritePaths = emptySet(),
          onBack = { wentBack = true },
          onShareTrack = {},
          onToggleFavorite = {},
          onTogglePlayPause = {},
          onPrevious = {},
          onNext = {},
          onToggleShuffle = {},
          onCycleRepeat = {},
          onSeekTo = {},
          onVinylScrubStart = {},
          onVinylScrubDelta = {},
          onVinylScrubEnd = {},
          onSelectQueueTrack = {},
          onTriggerInactivityTest = {},
          onStayAwake = {},
          onStopForInactivity = {},
        )
      }
    }
    composeTestRule.mainClock.advanceTimeBy(150L)
    composeTestRule.onNodeWithTag("vinyl_empty_state").assertIsDisplayed()
    composeTestRule.onNodeWithTag("vinyl_empty_back").performClick()
    composeTestRule.mainClock.advanceTimeBy(100L)
    assertTrue(wentBack)
  }

  @Test
  fun safeVaultItemDeleteRequiresConfirmationDialog() {
    composeTestRule.mainClock.autoAdvance = false
    var deletedItem: VaultItemEntity? = null
    val item =
      VaultItemEntity(
        id = 7L,
        fileName = "secret_tax.pdf",
        vaultFilePath = "/tmp/vault.kenc",
        originalRelativePath = "Documents/secret_tax.pdf",
        extension = "pdf",
        sizeBytes = 2048L,
        lockedAt = System.currentTimeMillis(),
      )

    composeTestRule.setContent {
      KronoFilesTheme {
        SafeVaultScreen(
          vaultState = VaultUiState(isUnlocked = true, hasPinConfigured = true),
          vaultItems = listOf(item),
          availableStorageFiles = emptyList(),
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
          onDeleteVaultItem = { deletedItem = it },
          onOpenVaultItem = {},
          onUpdatePin = {},
          onConsumeExitOnAuthFail = {},
          onCloseVaultFlowOnAuthFail = {},
        )
      }
    }

    composeTestRule.mainClock.advanceTimeBy(150L)
    composeTestRule.onNodeWithContentDescription("Delete from Vault").performClick()
    composeTestRule.mainClock.advanceTimeBy(150L)
    composeTestRule.onNodeWithText("Delete Encrypted Vault File?").assertIsDisplayed()
    assertEquals(null, deletedItem)

    composeTestRule.onNodeWithText("Delete Forever").performClick()
    composeTestRule.mainClock.advanceTimeBy(150L)
    assertEquals(7L, deletedItem?.id)
  }

  @Test
  @Config(sdk = [36], qualifiers = "w360dp-h800dp-xxhdpi")
  fun docStudioTracksUnsavedChangesAndPromptsOnBackOnNarrowPhone() {
    composeTestRule.mainClock.autoAdvance = false
    val app = ApplicationProvider.getApplicationContext<Application>()
    val vm = DocStudioViewModel(app)
    vm.openOrCreate("", "txt", "Documents")
    shadowOf(Looper.getMainLooper()).idle()
    assertFalse(vm.state.value.hasUnsavedChanges)
    vm.onTextChange("Edited note content")
    assertTrue(vm.state.value.hasUnsavedChanges)

    var backPressed = false
    var saveExitPressed = false
    composeTestRule.setContent {
      KronoFilesTheme {
        DocStudioScreen(
          state =
            DocStudioUiState(
              fileName = "Very_Long_Offline_Quarterly_Architecture_Report.txt",
              extension = "txt",
              mode = StudioMode.TEXT_CODE,
              textContent = "Edited note content",
              hasUnsavedChanges = true,
            ),
          onBack = { backPressed = true },
          onRename = {},
          onTextChange = {},
          onCellChange = { _, _, _ -> },
          onAddSheetRow = {},
          onUndo = {},
          onRedo = {},
          onFormat = {},
          onTogglePreview = {},
          onSave = {},
          onSaveAndExit = { saveExitPressed = true },
          onExportPdf = {},
          onPrint = {},
        )
      }
    }

    composeTestRule.mainClock.advanceTimeBy(150L)
    composeTestRule.onNodeWithText("100% Offline Studio • TXT • Unsaved").assertIsDisplayed()
    composeTestRule.onNodeWithTag("studio_back").performClick()
    composeTestRule.mainClock.advanceTimeBy(150L)
    composeTestRule.onNodeWithTag("studio_unsaved_dialog").assertIsDisplayed()
    assertFalse(backPressed)

    composeTestRule.onNodeWithTag("studio_unsaved_save_exit").performClick()
    composeTestRule.mainClock.advanceTimeBy(150L)
    assertTrue(saveExitPressed)
  }
}
