package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.model.NotificationCategory
import com.example.model.NotificationSeverity

class KronoConverters {
  @TypeConverter
  fun fromCategory(value: NotificationCategory): String = value.name

  @TypeConverter
  fun toCategory(value: String): NotificationCategory =
    runCatching { NotificationCategory.valueOf(value) }
      .getOrDefault(NotificationCategory.ACTIVITY)

  @TypeConverter
  fun fromSeverity(value: NotificationSeverity): String = value.name

  @TypeConverter
  fun toSeverity(value: String): NotificationSeverity =
    runCatching { NotificationSeverity.valueOf(value) }
      .getOrDefault(NotificationSeverity.CYAN_INFO)
}

@Database(
  entities =
    [
      PlaylistEntity::class,
      PlaylistTrackEntity::class,
      VaultItemEntity::class,
      NotificationEntity::class,
      SearchHistoryEntity::class,
      FavoriteTrackEntity::class,
      SyncedFileEntity::class,
      TrashItemEntity::class,
      PinnedItemEntity::class,
      IntentQueueEntity::class,
      ChronoMemoryEntity::class,
      SafeDropEntity::class,
      MediaBookmarkEntity::class,
      FileTagNoteEntity::class,
    ],
  version = 6,
  exportSchema = false,
)
@TypeConverters(KronoConverters::class)
abstract class KronoDatabase : RoomDatabase() {
  abstract fun playlistDao(): PlaylistDao

  abstract fun vaultDao(): VaultDao

  abstract fun notificationDao(): NotificationDao

  abstract fun searchHistoryDao(): SearchHistoryDao

  abstract fun favoriteTrackDao(): FavoriteTrackDao

  abstract fun syncedFileDao(): SyncedFileDao

  abstract fun trashDao(): TrashDao

  abstract fun pinnedDao(): PinnedDao

  abstract fun intentQueueDao(): IntentQueueDao

  abstract fun chronoMemoryDao(): ChronoMemoryDao

  abstract fun safeDropDao(): SafeDropDao

  abstract fun mediaBookmarkDao(): MediaBookmarkDao

  abstract fun fileTagNoteDao(): FileTagNoteDao

  companion object {
    @Volatile private var INSTANCE: KronoDatabase? = null

    val MIGRATION_1_2 =
      object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `playlists` (
              `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
              `name` TEXT NOT NULL,
              `createdAt` INTEGER NOT NULL
            )
            """.trimIndent()
          )
          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `playlist_tracks` (
              `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
              `playlistId` INTEGER NOT NULL,
              `filePath` TEXT NOT NULL,
              `title` TEXT NOT NULL,
              `artist` TEXT NOT NULL,
              `album` TEXT NOT NULL,
              `durationMs` INTEGER NOT NULL,
              `sortOrder` INTEGER NOT NULL
            )
            """.trimIndent()
          )
          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `vault_items` (
              `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
              `fileName` TEXT NOT NULL,
              `vaultFilePath` TEXT NOT NULL,
              `originalRelativePath` TEXT NOT NULL,
              `extension` TEXT NOT NULL,
              `sizeBytes` INTEGER NOT NULL,
              `lockedAt` INTEGER NOT NULL
            )
            """.trimIndent()
          )
          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `notifications` (
              `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
              `title` TEXT NOT NULL,
              `message` TEXT NOT NULL,
              `category` TEXT NOT NULL,
              `severity` TEXT NOT NULL,
              `actionLabel` TEXT,
              `actionRoute` TEXT,
              `isRead` INTEGER NOT NULL,
              `createdAt` INTEGER NOT NULL
            )
            """.trimIndent()
          )
          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `search_history` (
              `query` TEXT NOT NULL,
              `searchedAt` INTEGER NOT NULL,
              PRIMARY KEY(`query`)
            )
            """.trimIndent()
          )
          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `favorite_tracks` (
              `filePath` TEXT NOT NULL,
              `favoritedAt` INTEGER NOT NULL,
              PRIMARY KEY(`filePath`)
            )
            """.trimIndent()
          )
          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `synced_files` (
              `filePath` TEXT NOT NULL,
              `sizeBytes` INTEGER NOT NULL,
              `lastModifiedMs` INTEGER NOT NULL,
              `sha256Hash` TEXT NOT NULL,
              `driveFileId` TEXT NOT NULL,
              `syncedAtMs` INTEGER NOT NULL,
              PRIMARY KEY(`filePath`)
            )
            """.trimIndent()
          )
        }
      }

    val MIGRATION_2_3 =
      object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `trash_items` (
              `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
              `fileName` TEXT NOT NULL,
              `trashFilePath` TEXT NOT NULL,
              `originalAbsolutePath` TEXT NOT NULL,
              `originalRelativePath` TEXT NOT NULL,
              `isDirectory` INTEGER NOT NULL,
              `extension` TEXT NOT NULL,
              `kindName` TEXT NOT NULL,
              `sizeBytes` INTEGER NOT NULL,
              `trashedAtMs` INTEGER NOT NULL
            )
            """.trimIndent()
          )
          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `pinned_items` (
              `absolutePath` TEXT NOT NULL,
              `name` TEXT NOT NULL,
              `relativePath` TEXT NOT NULL,
              `isDirectory` INTEGER NOT NULL,
              `extension` TEXT NOT NULL,
              `sizeBytes` INTEGER NOT NULL,
              `lastModifiedMs` INTEGER NOT NULL,
              `contentUri` TEXT,
              `pinnedAtMs` INTEGER NOT NULL,
              PRIMARY KEY(`absolutePath`)
            )
            """.trimIndent()
          )
        }
      }

    val MIGRATION_3_4 =
      object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `intent_queue` (
              `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
              `filePath` TEXT NOT NULL,
              `fileName` TEXT NOT NULL,
              `relativePath` TEXT NOT NULL,
              `isDirectory` INTEGER NOT NULL,
              `sizeBytes` INTEGER NOT NULL,
              `actionTypeName` TEXT NOT NULL,
              `note` TEXT NOT NULL,
              `targetFolderPath` TEXT NOT NULL,
              `contentUri` TEXT,
              `queuedAtMs` INTEGER NOT NULL
            )
            """.trimIndent()
          )
          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `chrono_memory` (
              `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
              `filePath` TEXT NOT NULL,
              `fileName` TEXT NOT NULL,
              `folderContext` TEXT NOT NULL,
              `actionLabel` TEXT NOT NULL,
              `sizeBytes` INTEGER NOT NULL,
              `kindName` TEXT NOT NULL,
              `recordedAtMs` INTEGER NOT NULL
            )
            """.trimIndent()
          )
          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `safe_drop_items` (
              `filePath` TEXT NOT NULL,
              `fileName` TEXT NOT NULL,
              `relativePath` TEXT NOT NULL,
              `parentRelativePath` TEXT NOT NULL,
              `isDirectory` INTEGER NOT NULL,
              `sizeBytes` INTEGER NOT NULL,
              `lastModifiedMs` INTEGER NOT NULL,
              `extension` TEXT NOT NULL,
              `kindName` TEXT NOT NULL,
              `contentUri` TEXT,
              `stagedAtMs` INTEGER NOT NULL,
              PRIMARY KEY(`filePath`)
            )
            """.trimIndent()
          )
          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `media_bookmarks` (
              `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
              `mediaPath` TEXT NOT NULL,
              `mediaName` TEXT NOT NULL,
              `isVideo` INTEGER NOT NULL,
              `positionMs` INTEGER NOT NULL,
              `label` TEXT NOT NULL,
              `createdAtMs` INTEGER NOT NULL
            )
            """.trimIndent()
          )
        }
      }

    val MIGRATION_4_5 =
      object : Migration(4, 5) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_playlist_tracks_playlistId_sortOrder` ON `playlist_tracks` (`playlistId`, `sortOrder`)"
          )
          db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_playlist_tracks_filePath` ON `playlist_tracks` (`filePath`)"
          )
          db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_notifications_createdAt` ON `notifications` (`createdAt`)"
          )
          db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_notifications_isRead` ON `notifications` (`isRead`)"
          )
          db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_intent_queue_filePath` ON `intent_queue` (`filePath`)"
          )
          db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_intent_queue_queuedAtMs` ON `intent_queue` (`queuedAtMs`)"
          )
          db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_chrono_memory_filePath_recordedAtMs` ON `chrono_memory` (`filePath`, `recordedAtMs`)"
          )
          db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_chrono_memory_recordedAtMs` ON `chrono_memory` (`recordedAtMs`)"
          )
          db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_media_bookmarks_mediaPath_positionMs` ON `media_bookmarks` (`mediaPath`, `positionMs`)"
          )
        }
      }

    val MIGRATION_5_6 =
      object : Migration(5, 6) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `file_tags_notes` (
              `filePath` TEXT NOT NULL,
              `tagLabel` TEXT NOT NULL,
              `tagColorHex` INTEGER NOT NULL,
              `stickyNote` TEXT NOT NULL,
              `updatedAtMs` INTEGER NOT NULL,
              PRIMARY KEY(`filePath`)
            )
            """.trimIndent()
          )
          db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_file_tags_notes_tagLabel` ON `file_tags_notes` (`tagLabel`)"
          )
          db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_file_tags_notes_updatedAtMs` ON `file_tags_notes` (`updatedAtMs`)"
          )
        }
      }

    fun getInstance(context: Context): KronoDatabase {
      return INSTANCE
        ?: synchronized(this) {
          val instance =
            Room.databaseBuilder(
                context.applicationContext,
                KronoDatabase::class.java,
                "kronofiles_db",
              )
              .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
              .fallbackToDestructiveMigration(dropAllTables = true)
              .build()
          INSTANCE = instance
          instance
        }
    }
  }
}
