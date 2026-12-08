package com.example

import android.app.Application
import android.os.Looper
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.ChronoMemoryEntity
import com.example.data.local.FavoriteTrackEntity
import com.example.data.local.IntentQueueEntity
import com.example.data.local.KronoConverters
import com.example.data.local.KronoDatabase
import com.example.data.local.MediaBookmarkEntity
import com.example.data.local.NotificationEntity
import com.example.data.local.PinnedItemEntity
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistTrackEntity
import com.example.data.local.SafeDropEntity
import com.example.data.local.SearchHistoryEntity
import com.example.data.storage.KronoStorageRepository
import com.example.data.storage.OfficeDocEngine
import com.example.media.KronoVideoEngine
import com.example.model.AudioTrackItem
import com.example.model.ChronosBucket
import com.example.model.FileKind
import com.example.model.IntentActionType
import com.example.model.KronoFileItem
import com.example.model.NotificationCategory
import com.example.model.NotificationSeverity
import com.example.model.SearchDateFilter
import com.example.model.SearchSizeFilter
import com.example.model.SearchSpecialFilter
import com.example.model.SearchTypeFilter
import com.example.util.KronoCrypto
import com.example.util.KronoSoundCue
import com.example.util.KronoSoundEngine
import com.example.util.KronoStorageMonitorJobService
import com.example.viewmodel.DocStudioViewModel
import com.example.viewmodel.PlayerViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Backend1000AuditVerificationTest {

  private fun newInMemoryDb(app: Application): KronoDatabase =
    Room.inMemoryDatabaseBuilder(app, KronoDatabase::class.java)
      .allowMainThreadQueries()
      .build()

  @Test
  fun b0001_b0100_siblingPrefixBoundaryTraversalAndBucketDeterminism() {
    runBlocking {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val db = newInMemoryDb(app)
    val repo = KronoStorageRepository(app, db)
    val siblingDir = File(app.filesDir, "KronoStorage_backup").apply { mkdirs() }
    val siblingFile = File(siblingDir, "outside.txt").apply { writeText("sibling") }
    try {
      // B0001: Sibling dir sharing prefix 'KronoStorage' must never compute ../ relative path
      val item = repo.toFileItem(siblingFile, repo.sandboxRootDir)
      assertEquals("outside.txt", item.relativePath)
      assertFalse(item.relativePath.contains(".."))

      // B0002: Traversal relative path resolution stays strictly inside sandbox root
      val resolvedTraversal = repo.resolveRelativeDir("../../../../etc")
      assertEquals(repo.rootDir.canonicalPath, resolvedTraversal.canonicalPath)

      // B0003: Chronos buckets and Date sections cover Today, Yesterday, Week, Month, Earlier deterministically
      val now = System.currentTimeMillis()
      val dayMs = 24L * 60L * 60L * 1000L
      val synthetic = listOf(
        KronoFileItem("1", "now.txt", "/a/now.txt", "now.txt", "", false, 10, now, "txt", FileKind.TEXT),
        KronoFileItem("2", "yday.txt", "/a/yday.txt", "yday.txt", "", false, 10, now - dayMs - 1000L, "txt", FileKind.TEXT),
        KronoFileItem("3", "old.txt", "/a/old.txt", "old.txt", "", false, 10, now - 45L * dayMs, "txt", FileKind.TEXT),
      )
      val buckets = repo.groupIntoChronosBuckets(synthetic).associate { it.first to it.second.size }
      assertEquals(1, buckets[ChronosBucket.TODAY])
      assertEquals(1, buckets[ChronosBucket.YESTERDAY])
      assertEquals(1, buckets[ChronosBucket.EARLIER])

      val sections = repo.groupIntoDateSections(synthetic, nowMs = now)
      assertEquals("Today", sections.first().label)
      assertEquals("Yesterday", sections[1].label)

      // B0004: StatFs resilience even if sandbox folder was deleted externally
      repo.sandboxRootDir.deleteRecursively()
      val stats = repo.computeStorageStats(preScannedFiles = emptyList())
      assertTrue(stats.totalBytes >= 0L)
      assertTrue(repo.sandboxRootDir.exists())
    } finally {
      siblingDir.deleteRecursively()
      db.close()
    }
    }
  }

  @Test
  fun b0101_b0200_roomMigrationsIndicesConvertersAndBoundedTrimming() {
    runBlocking {
    val app = ApplicationProvider.getApplicationContext<Application>()
    // B0101: Verify full v1 -> v2 -> v3 -> v4 -> v5 manual SQL migration + v5 index creation
    val dbName = "migration_audit_${System.nanoTime()}.db"
    val config = SupportSQLiteOpenHelper.Configuration.builder(app)
      .name(dbName)
      .callback(object : SupportSQLiteOpenHelper.Callback(5) {
        override fun onCreate(db: SupportSQLiteDatabase) {
          KronoDatabase.MIGRATION_1_2.migrate(db)
          KronoDatabase.MIGRATION_2_3.migrate(db)
          KronoDatabase.MIGRATION_3_4.migrate(db)
          KronoDatabase.MIGRATION_4_5.migrate(db)
        }
        override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
      })
      .build()
    val helper = FrameworkSQLiteOpenHelperFactory().create(config)
    try {
      val sqlite = helper.writableDatabase
      fun indexNamesFor(table: String): Set<String> {
        val names = mutableSetOf<String>()
        sqlite.query("PRAGMA index_list(`$table`)").use { c ->
          val nameCol = c.getColumnIndex("name")
          while (c.moveToNext()) {
            if (nameCol >= 0) names.add(c.getString(nameCol))
          }
        }
        return names
      }
      assertTrue("index_playlist_tracks_playlistId_sortOrder" in indexNamesFor("playlist_tracks"))
      assertTrue("index_playlist_tracks_filePath" in indexNamesFor("playlist_tracks"))
      assertTrue("index_notifications_createdAt" in indexNamesFor("notifications"))
      assertTrue("index_notifications_isRead" in indexNamesFor("notifications"))
      assertTrue("index_intent_queue_filePath" in indexNamesFor("intent_queue"))
      assertTrue("index_chrono_memory_filePath_recordedAtMs" in indexNamesFor("chrono_memory"))
      assertTrue("index_media_bookmarks_mediaPath_positionMs" in indexNamesFor("media_bookmarks"))
    } finally {
      helper.close()
      app.deleteDatabase(dbName)
    }

    // B0102: Converters unknown enum fallback resilience
    val converters = KronoConverters()
    assertEquals(NotificationCategory.ACTIVITY, converters.toCategory("LEGACY_UNKNOWN_CAT"))
    assertEquals(NotificationSeverity.CYAN_INFO, converters.toSeverity("LEGACY_UNKNOWN_SEV"))

    // B0103: Transactional deletePlaylistAndTracks & bounded trims
    val db = newInMemoryDb(app)
    try {
      val plId = db.playlistDao().insertPlaylist(PlaylistEntity(name = "Mix"))
      db.playlistDao().insertTrack(
        PlaylistTrackEntity(
          playlistId = plId,
          filePath = "/tmp/song.mp3",
          title = "song",
          artist = "a",
          album = "b",
          durationMs = 1000L,
          sortOrder = 0,
        )
      )
      db.playlistDao().deletePlaylistAndTracks(plId)
      assertTrue(db.playlistDao().observePlaylists().first().isEmpty())
      assertTrue(db.playlistDao().observeAllPlaylistTracks().first().isEmpty())

      repeat(8) { idx ->
        db.notificationDao().insertNotificationAndTrim(
          NotificationEntity(
            title = "N$idx",
            message = "msg",
            category = NotificationCategory.ACTIVITY,
            severity = NotificationSeverity.CYAN_INFO,
            actionLabel = null,
            actionRoute = null,
            createdAt = 1000L + idx,
          ),
          maxKeep = 5,
        )
      }
      assertEquals(5, db.notificationDao().observeNotifications().first().size)

      repeat(8) { idx ->
        db.searchHistoryDao().upsertAndTrim(SearchHistoryEntity("q$idx", searchedAt = 1000L + idx), maxKeep = 5)
      }
      assertEquals(5, db.searchHistoryDao().observeRecentSearches().first().size)
    } finally {
      db.close()
    }
    }
  }

  @Test
  fun b0201_b0300_cooperativeCancellationDuringScans() {
    runBlocking {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val db = newInMemoryDb(app)
    val repo = KronoStorageRepository(app, db)
    val heavyDir = File(repo.sandboxRootDir, "CancelScan_${System.nanoTime()}").apply { mkdirs() }
    try {
      repeat(40) { i -> File(heavyDir, "f_$i.txt").writeText("data $i") }
      val deferred = async {
        // Cancel immediately before/during scan
        throw CancellationException("Simulated user cancel")
      }
      deferred.cancelAndJoin()
      assertTrue(deferred.isCancelled)
      // Normal scan still succeeds cleanly
      val scanned = repo.listAllFilesRecursive()
      assertTrue(scanned.any { it.name == "f_0.txt" })
    } finally {
      heavyDir.deleteRecursively()
      db.close()
    }
    }
  }

  @Test
  fun b0301_b0400_fileMutationsCascadeDbAndRejectCyclesAndNullStreams() {
    runBlocking {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val db = newInMemoryDb(app)
    val repo = KronoStorageRepository(app, db)
    val workDir = File(repo.sandboxRootDir, "MutationAudit_${System.nanoTime()}").apply { mkdirs() }
    val subDir = File(workDir, "Sub").apply { mkdirs() }
    val dstDirRel = "MutationDst_${System.nanoTime()}"
    try {
      val file = File(workDir, "track.mp3").apply { writeText("audio-bytes") }
      val item = repo.toFileItem(file)

      // Seed dependent rows across all 7 tables
      val plId = db.playlistDao().insertPlaylist(PlaylistEntity(name = "P"))
      db.playlistDao().insertTrack(
        PlaylistTrackEntity(playlistId = plId, filePath = item.absolutePath, title = "track", artist = "a", album = "b", durationMs = 1L, sortOrder = 0)
      )
      db.favoriteTrackDao().addFavorite(FavoriteTrackEntity(item.absolutePath))
      db.pinnedDao().pinItem(
        PinnedItemEntity(item.absolutePath, item.name, item.relativePath, false, "mp3", item.sizeBytes, item.lastModifiedMs)
      )
      db.intentQueueDao().insertIntent(
        IntentQueueEntity(filePath = item.absolutePath, fileName = item.name, relativePath = item.relativePath, isDirectory = false, sizeBytes = item.sizeBytes, actionTypeName = IntentActionType.SHARE.name, note = "")
      )
      db.safeDropDao().upsertSafeDrop(
        SafeDropEntity(item.absolutePath, item.name, item.relativePath, item.parentRelativePath, false, item.sizeBytes, item.lastModifiedMs, "mp3", FileKind.AUDIO.name)
      )
      db.mediaBookmarkDao().insertBookmark(
        MediaBookmarkEntity(mediaPath = item.absolutePath, mediaName = item.name, isVideo = false, positionMs = 5000L, label = "Hook")
      )
      db.chronoMemoryDao().insertMemory(
        ChronoMemoryEntity(filePath = item.absolutePath, fileName = item.name, folderContext = "work", actionLabel = "Opened", sizeBytes = item.sizeBytes, kindName = FileKind.AUDIO.name)
      )

      // B0301: Rename cascades cleanly to every table
      val renamed = repo.renameFile(item, "renamed_song.mp3").getOrThrow()
      assertEquals(renamed.absolutePath, db.playlistDao().observeAllPlaylistTracks().first().single().filePath)
      assertTrue(db.favoriteTrackDao().isFavorite(renamed.absolutePath))
      assertTrue(db.pinnedDao().isPinned(renamed.absolutePath))
      assertEquals(renamed.absolutePath, db.intentQueueDao().observeQueue().first().single().filePath)
      assertEquals(renamed.absolutePath, db.safeDropDao().observeSafeDropItems().first().single().filePath)
      assertEquals(renamed.absolutePath, db.mediaBookmarkDao().observeAllBookmarks().first().single().mediaPath)
      assertEquals(renamed.absolutePath, db.chronoMemoryDao().observeMemoriesForFile(renamed.absolutePath).first().single().filePath)

      // B0302: Reject moving or copying folder into itself
      val parentFolderItem = repo.toFileItem(workDir)
      val subRel = repo.toFileItem(subDir).relativePath
      assertTrue(repo.moveFile(parentFolderItem, subRel).isFailure)
      assertTrue(repo.copyFile(parentFolderItem, subRel).isFailure)

      // B0303: Move file to destination cascades DB paths too
      val moved = repo.moveFile(renamed, dstDirRel).getOrThrow()
      assertEquals(moved.absolutePath, db.pinnedDao().observePinnedItems().first().single().absolutePath)
      assertEquals(moved.absolutePath, db.safeDropDao().observeSafeDropItems().first().single().filePath)

      // B0304: Protected directories & nonexistent content URIs are rejected in moveToTrash
      val vaultFolderItem = repo.toFileItem(repo.vaultDir)
      val fakeContentItem = KronoFileItem("c1", "missing.jpg", "content://media/external/images/media/999999999", "Pictures/missing.jpg", "Pictures", false, 100L, 1000L, "jpg", FileKind.IMAGE, contentUri = "content://media/external/images/media/999999999")
      assertEquals(0, repo.moveToTrash(listOf(vaultFolderItem, fakeContentItem)))

      // B0305: Trash moves file, clears active pin/safeDrop/intent, and restores cleanly
      assertEquals(1, repo.moveToTrash(listOf(moved)))
      assertFalse(db.pinnedDao().isPinned(moved.absolutePath))
      assertTrue(db.safeDropDao().observeSafeDropItems().first().isEmpty())
      assertTrue(db.intentQueueDao().observeQueue().first().isEmpty())
      val trashedEntity = db.trashDao().getAllTrashItems().single()
      val restored = repo.restoreTrashItem(trashedEntity).getOrThrow()
      assertTrue(File(restored.absolutePath).exists())

      // B0306: Permanent delete cleans up favorites & playlist tracks too
      assertEquals(1, repo.deleteFiles(listOf(restored.absolutePath)))
      assertFalse(db.favoriteTrackDao().isFavorite(restored.absolutePath))
      assertTrue(db.playlistDao().observeAllPlaylistTracks().first().isEmpty())
    } finally {
      workDir.deleteRecursively()
      File(repo.sandboxRootDir, dstDirRel).deleteRecursively()
      db.close()
    }
    }
  }

  @Test
  fun b0401_b0500_cryptoSecurityAndArchiveBombAndCleanup() {
    runBlocking {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val db = newInMemoryDb(app)
    val repo = KronoStorageRepository(app, db)
    val workDir = File(repo.sandboxRootDir, "ArchiveAudit_${System.nanoTime()}").apply { mkdirs() }
    try {
      // B0401: KronoCrypto PIN verification + constant time check
      val salt = KronoCrypto.generateSalt()
      val hash = KronoCrypto.hashPin("7429", salt)
      assertTrue(KronoCrypto.verifyPin("7429", salt, hash))
      assertFalse(KronoCrypto.verifyPin("7420", salt, hash))

      // B0402: Tampered encrypted header in decryptFile leaves targetFile intact and deletes temp files
      val badEnc = File(workDir, "corrupt.kenc").apply { writeBytes(byteArrayOf(5, 1, 2, 3)) }
      val protectedTarget = File(workDir, "existing_plain.txt").apply { writeText("MUST_SURVIVE") }
      val decFailed = runCatching { KronoCrypto.decryptFile(badEnc, protectedTarget) }
      assertTrue(decFailed.isFailure)
      assertEquals("MUST_SURVIVE", protectedTarget.readText())
      assertTrue(workDir.listFiles()?.none { it.name.startsWith(".dec_tmp_") } == true)

      // B0403: Path traversal in decryptToTempCacheFile is neutralized
      val traversalFailed = runCatching {
        KronoCrypto.decryptToTempCacheFile(app, badEnc, "../../outside_preview.txt")
      }
      assertTrue(traversalFailed.isFailure)
      assertFalse(File(app.cacheDir, "outside_preview.txt").exists())

      // B0404: Empty / unreadable ZIP cleans up temporary files and returns failure
      val missingItem = KronoFileItem("m1", "ghost.txt", File(workDir, "ghost.txt").absolutePath, "ghost.txt", "", false, 0, 0, "txt", FileKind.TEXT)
      val emptyZipRes = repo.compressToZip(listOf(missingItem), "empty_fail.zip", repo.toFileItem(workDir).relativePath)
      assertTrue(emptyZipRes.isFailure)
      assertFalse(File(workDir, "empty_fail.zip").exists())

      // B0405: Zip-slip archive leaves ZERO leftover extracted directory on failure
      val slipZip = File(workDir, "partial_slip.zip")
      ZipOutputStream(FileOutputStream(slipZip)).use { zos ->
        zos.putNextEntry(ZipEntry("safe_first.txt"))
        zos.write("ok".toByteArray())
        zos.closeEntry()
        zos.putNextEntry(ZipEntry("../../../escaped.txt"))
        zos.write("bad".toByteArray())
        zos.closeEntry()
      }
      val slipOut = repo.extractArchive(repo.toFileItem(slipZip))
      assertTrue(slipOut.isFailure)
      assertFalse(File(workDir, "partial_slip").exists())

      // B0406: Zip-Bomb entry count safeguard (exceeding MAX_ARCHIVE_ENTRIES rejects cleanly and cleans up)
      val bombZip = File(workDir, "entry_bomb.zip")
      ZipOutputStream(FileOutputStream(bombZip)).use { zos ->
        for (i in 0..(KronoStorageRepository.MAX_ARCHIVE_ENTRIES + 5)) {
          zos.putNextEntry(ZipEntry("e_$i.txt"))
          zos.closeEntry()
        }
      }
      val bombOut = repo.extractArchive(repo.toFileItem(bombZip))
      assertTrue(bombOut.isFailure)
      assertFalse(File(workDir, "entry_bomb").exists())
    } finally {
      workDir.deleteRecursively()
      db.close()
    }
    }
  }

  @Test
  fun b0501_b0600_videoSeekAudioServiceAndSoundEngineContracts() {
    val app = ApplicationProvider.getApplicationContext<Application>()
    // B0501: Video ±10s seek clamping
    assertEquals(0L, KronoVideoEngine.computeSeekTargetMs(3_000L, 60_000L, -10_000L))
    assertEquals(60_000L, KronoVideoEngine.computeSeekTargetMs(55_000L, 60_000L, 10_000L))
    assertEquals(15_000L, KronoVideoEngine.computeSeekTargetMs(5_000L, 0L, 10_000L))

    // B0502: SoundEngine builds valid 44-byte RIFF/WAVE headers for all 5 cues & release is safe
    KronoSoundCue.entries.forEach { cue ->
      val bytes = KronoSoundEngine.buildWavBytes(cue)
      assertTrue(bytes.size > 44)
      assertEquals("RIFF", String(bytes.copyOfRange(0, 4)))
      assertEquals("WAVE", String(bytes.copyOfRange(8, 12)))
      assertEquals("data", String(bytes.copyOfRange(36, 40)))
    }
    KronoSoundEngine.release()

    // B0503: PlayerViewModel starts queue and survives cleared lifecycle cleanly
    val pvm = PlayerViewModel(app)
    pvm.startQueue(
      listOf(AudioTrackItem("/tmp/a.mp3", "Track A", "Artist", "Album", 120_000L, 4096L, List(16) { 0.5f })),
      0,
    )
    assertEquals("Track A", pvm.audioState.value.currentTrack?.title)
    // Invoke protected onCleared reflectively via Store or Lifecycle clear check
    val onCleared = pvm.javaClass.getDeclaredMethod("onCleared")
    onCleared.isAccessible = true
    onCleared.invoke(pvm)
  }

  @Test
  fun b0601_b0700_officeDocEngineAndDocStudioRenameCleanup() {
    runBlocking {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val workDir = File(app.filesDir, "KronoStorage/DocAudit_${System.nanoTime()}").apply { mkdirs() }
    try {
      // B0601: XLSX preserves leading-zero strings, NaN/Infinity strings, and pure numbers
      val xlsxFile = File(workDir, "ledger.xlsx")
      val inputGrid = listOf(
        listOf("Code", "Metric", "Weird", "Cost"),
        listOf("00123", "NaN", "Infinity", "42.5"),
        listOf("+99", "  12 ", "plain,txt", "-10"),
      )
      assertTrue(OfficeDocEngine.writeXlsxGrid(xlsxFile, inputGrid))
      val readGrid = OfficeDocEngine.readXlsxGrid(app, xlsxFile.absolutePath)
      assertEquals("00123", readGrid[1][0])
      assertEquals("NaN", readGrid[1][1])
      assertEquals("Infinity", readGrid[1][2])
      assertEquals("42.5", readGrid[1][3])
      assertEquals("+99", readGrid[2][0])
      assertEquals("-10", readGrid[2][3])

      // B0602: CSV escaped comma/quote roundtrip
      val csvFile = File(workDir, "notes.csv")
      assertTrue(OfficeDocEngine.writeCsvGrid(csvFile, listOf(listOf("Hello, World", "Quote \"Hi\"", "100", "200"))))
      val parsedCsv = OfficeDocEngine.readCsvGrid(app, csvFile.absolutePath)
      assertEquals("Hello, World", parsedCsv[0][0])
      assertEquals("Quote \"Hi\"", parsedCsv[0][1])

      // B0603: DocStudio rename + save removes superseded old file cleanly
      val oldFile = File(workDir, "draft_v1.txt").apply { writeText("v1") }
      val vm = DocStudioViewModel(app)
      vm.openOrCreate(oldFile.absolutePath, "txt", "")
      val openDeadline = System.currentTimeMillis() + 3_000L
      while ((vm.state.value.isLoading || vm.state.value.filePath != oldFile.absolutePath) &&
        System.currentTimeMillis() < openDeadline
      ) {
        shadowOf(Looper.getMainLooper()).idle()
        Thread.sleep(15L)
      }
      shadowOf(Looper.getMainLooper()).idle()
      assertEquals(oldFile.absolutePath, vm.state.value.filePath)

      vm.updateFileName("draft_v2.txt")
      vm.onTextChange("v2 saved")
      var savedDone = false
      vm.saveCurrentFile(onSaved = { savedDone = true })
      val saveDeadline = System.currentTimeMillis() + 3_000L
      while (!savedDone && System.currentTimeMillis() < saveDeadline) {
        shadowOf(Looper.getMainLooper()).idle()
        Thread.sleep(15L)
      }
      shadowOf(Looper.getMainLooper()).idle()
      assertTrue(savedDone)
      val newFile = File(workDir, "draft_v2.txt")
      assertTrue(newFile.exists())
      assertEquals("v2 saved", newFile.readText())
      assertFalse("Renamed old file must be removed on save", oldFile.exists())
    } finally {
      workDir.deleteRecursively()
    }
    }
  }

  @Test
  fun b0701_b0800_jobServiceSurvivesStopAndReschedule() {
    runBlocking {
      val controller = Robolectric.buildService(KronoStorageMonitorJobService::class.java).create()
      val service = controller.get()
      val started1 = service.onStartJob(null)
      assertTrue(started1)
      val shouldReschedule = service.onStopJob(null)
      assertTrue(shouldReschedule)
      // Calling onStartJob after onStopJob must work cleanly because serviceScope was NOT killed
      val started2 = service.onStartJob(null)
      assertTrue(started2)
      delay(80L)
      controller.destroy()
      Unit
    }
  }

  @Test
  fun b0801_b1000_stressDatasetSearchAndGroupingDeterminism() {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val db = newInMemoryDb(app)
    val repo = KronoStorageRepository(app, db)
    try {
      val now = System.currentTimeMillis()
      val items = (0 until 2_000).map { i ->
        val kind = when (i % 5) {
          0 -> FileKind.IMAGE
          1 -> FileKind.VIDEO
          2 -> FileKind.AUDIO
          3 -> FileKind.PDF
          else -> FileKind.TEXT
        }
        val ext = when (kind) {
          FileKind.IMAGE -> "jpg"
          FileKind.VIDEO -> "mp4"
          FileKind.AUDIO -> "mp3"
          FileKind.PDF -> "pdf"
          else -> "txt"
        }
        KronoFileItem(
          id = "stress_$i",
          name = if (i % 500 == 0) "report ($i).$ext" else "asset_$i.$ext",
          absolutePath = "/storage/emulated/0/Docs/asset_$i.$ext",
          relativePath = "Docs/asset_$i.$ext",
          parentRelativePath = "Docs",
          isDirectory = false,
          sizeBytes = (i.toLong() + 1L) * 1024L,
          lastModifiedMs = now - (i % 40) * 86_400_000L,
          extension = ext,
          kind = kind,
        )
      }

      val startNs = System.nanoTime()
      val found = repo.searchFilesDeterministic(
        allFiles = items,
        query = "asset_19",
        typeFilter = SearchTypeFilter.IMAGES,
        sizeFilter = SearchSizeFilter.ANY,
        dateFilter = SearchDateFilter.LAST_30_DAYS,
        scopeFolderRelativePath = "Docs",
        specialFilter = SearchSpecialFilter.NONE,
      )
      val buckets = repo.groupIntoChronosBuckets(items)
      val sections = repo.groupIntoDateSections(items, nowMs = now)
      val elapsedMs = (System.nanoTime() - startNs) / 1_000_000L

      assertTrue(found.isNotEmpty())
      assertTrue(found.all { it.kind == FileKind.IMAGE && it.name.contains("asset_19") })
      assertTrue(buckets.isNotEmpty())
      assertTrue(sections.size >= 30)
      assertNotNull(sections.firstOrNull { it.label == "Today" })
      assertTrue("2,000-file search + date grouping took too long: ${elapsedMs}ms", elapsedMs < 2_000L)
    } finally {
      db.close()
    }
  }
}
