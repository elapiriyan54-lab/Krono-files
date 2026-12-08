package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.model.NotificationCategory
import com.example.model.NotificationSeverity

@Entity(tableName = "playlists")
data class PlaylistEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val name: String,
  val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "playlist_tracks",
  indices = [
    Index(value = ["playlistId", "sortOrder"]),
    Index(value = ["filePath"]),
  ],
)
data class PlaylistTrackEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val playlistId: Long,
  val filePath: String,
  val title: String,
  val artist: String,
  val album: String,
  val durationMs: Long,
  val sortOrder: Int,
)

@Entity(tableName = "vault_items")
data class VaultItemEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val fileName: String,
  val vaultFilePath: String,
  val originalRelativePath: String,
  val extension: String,
  val sizeBytes: Long,
  val lockedAt: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "notifications",
  indices = [
    Index(value = ["createdAt"]),
    Index(value = ["isRead"]),
  ],
)
data class NotificationEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val title: String,
  val message: String,
  val category: NotificationCategory,
  val severity: NotificationSeverity,
  val actionLabel: String?,
  val actionRoute: String?,
  val isRead: Boolean = false,
  val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "search_history")
data class SearchHistoryEntity(
  @PrimaryKey val query: String,
  val searchedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "favorite_tracks")
data class FavoriteTrackEntity(
  @PrimaryKey val filePath: String,
  val favoritedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "synced_files")
data class SyncedFileEntity(
  @PrimaryKey val filePath: String,
  val sizeBytes: Long,
  val lastModifiedMs: Long,
  val sha256Hash: String,
  val driveFileId: String,
  val syncedAtMs: Long = System.currentTimeMillis(),
)

@Entity(tableName = "trash_items")
data class TrashItemEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val fileName: String,
  val trashFilePath: String,
  val originalAbsolutePath: String,
  val originalRelativePath: String,
  val isDirectory: Boolean,
  val extension: String,
  val kindName: String,
  val sizeBytes: Long,
  val trashedAtMs: Long = System.currentTimeMillis(),
)

@Entity(tableName = "pinned_items")
data class PinnedItemEntity(
  @PrimaryKey val absolutePath: String,
  val name: String,
  val relativePath: String,
  val isDirectory: Boolean,
  val extension: String,
  val sizeBytes: Long,
  val lastModifiedMs: Long,
  val contentUri: String? = null,
  val pinnedAtMs: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "intent_queue",
  indices = [
    Index(value = ["filePath"]),
    Index(value = ["queuedAtMs"]),
  ],
)
data class IntentQueueEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val filePath: String,
  val fileName: String,
  val relativePath: String,
  val isDirectory: Boolean,
  val sizeBytes: Long,
  val actionTypeName: String,
  val note: String = "",
  val targetFolderPath: String = "",
  val contentUri: String? = null,
  val queuedAtMs: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "chrono_memory",
  indices = [
    Index(value = ["filePath", "recordedAtMs"]),
    Index(value = ["recordedAtMs"]),
  ],
)
data class ChronoMemoryEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val filePath: String,
  val fileName: String,
  val folderContext: String,
  val actionLabel: String,
  val sizeBytes: Long,
  val kindName: String,
  val recordedAtMs: Long = System.currentTimeMillis(),
)

@Entity(tableName = "safe_drop_items")
data class SafeDropEntity(
  @PrimaryKey val filePath: String,
  val fileName: String,
  val relativePath: String,
  val parentRelativePath: String,
  val isDirectory: Boolean,
  val sizeBytes: Long,
  val lastModifiedMs: Long,
  val extension: String,
  val kindName: String,
  val contentUri: String? = null,
  val stagedAtMs: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "media_bookmarks",
  indices = [
    Index(value = ["mediaPath", "positionMs"]),
  ],
)
data class MediaBookmarkEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val mediaPath: String,
  val mediaName: String,
  val isVideo: Boolean,
  val positionMs: Long,
  val label: String,
  val createdAtMs: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "file_tags_notes",
  indices = [
    Index(value = ["tagLabel"]),
    Index(value = ["updatedAtMs"]),
  ],
)
data class FileTagNoteEntity(
  @PrimaryKey val filePath: String,
  val tagLabel: String = "",
  val tagColorHex: Long = 0L,
  val stickyNote: String = "",
  val updatedAtMs: Long = System.currentTimeMillis(),
)



