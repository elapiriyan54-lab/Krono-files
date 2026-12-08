package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface PlaylistDao {
  @Query("SELECT * FROM playlists ORDER BY createdAt DESC")
  fun observePlaylists(): Flow<List<PlaylistEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertPlaylist(playlist: PlaylistEntity): Long

  @Query("DELETE FROM playlists WHERE id = :playlistId")
  suspend fun deletePlaylist(playlistId: Long)

  @Transaction
  suspend fun deletePlaylistAndTracks(playlistId: Long) {
    clearTracksForPlaylist(playlistId)
    deletePlaylist(playlistId)
  }

  @Query("SELECT * FROM playlist_tracks WHERE playlistId = :playlistId ORDER BY sortOrder ASC")
  fun observeTracksForPlaylist(playlistId: Long): Flow<List<PlaylistTrackEntity>>

  @Query("SELECT * FROM playlist_tracks ORDER BY playlistId ASC, sortOrder ASC")
  fun observeAllPlaylistTracks(): Flow<List<PlaylistTrackEntity>>

  @Query("SELECT COALESCE(MAX(sortOrder), -1) FROM playlist_tracks WHERE playlistId = :playlistId")
  suspend fun getMaxOrderForPlaylist(playlistId: Long): Int

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertTrack(track: PlaylistTrackEntity): Long

  @Update
  suspend fun updateTracks(tracks: List<PlaylistTrackEntity>)

  @Query("DELETE FROM playlist_tracks WHERE id = :trackId")
  suspend fun removeTrackFromPlaylist(trackId: Long)

  @Query("DELETE FROM playlist_tracks WHERE filePath = :path")
  suspend fun removeTracksByFilePath(path: String)

  @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId")
  suspend fun clearTracksForPlaylist(playlistId: Long)

  @Query("UPDATE playlist_tracks SET filePath = :newPath, title = :newTitle WHERE filePath = :oldPath")
  suspend fun updateTrackPath(oldPath: String, newPath: String, newTitle: String)
}

@Dao
interface VaultDao {
  @Query("SELECT * FROM vault_items ORDER BY lockedAt DESC")
  fun observeVaultItems(): Flow<List<VaultItemEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertVaultItem(item: VaultItemEntity): Long

  @Query("DELETE FROM vault_items WHERE id = :id")
  suspend fun deleteVaultItem(id: Long)
}

@Dao
interface NotificationDao {
  @Query("SELECT * FROM notifications ORDER BY createdAt DESC")
  fun observeNotifications(): Flow<List<NotificationEntity>>

  @Query("SELECT COUNT(*) FROM notifications WHERE isRead = 0")
  fun observeUnreadCount(): Flow<Int>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertNotification(notification: NotificationEntity): Long

  @Query(
    "DELETE FROM notifications WHERE id NOT IN (SELECT id FROM notifications ORDER BY createdAt DESC LIMIT :maxKeep)"
  )
  suspend fun trimOldest(maxKeep: Int = 200)

  @Transaction
  suspend fun insertNotificationAndTrim(notification: NotificationEntity, maxKeep: Int = 200): Long {
    val id = insertNotification(notification)
    trimOldest(maxKeep)
    return id
  }

  @Query("UPDATE notifications SET isRead = 1")
  suspend fun markAllRead()

  @Query("DELETE FROM notifications WHERE id = :id")
  suspend fun dismissNotification(id: Long)

  @Query("DELETE FROM notifications")
  suspend fun clearAll()
}

@Dao
interface SearchHistoryDao {
  @Query("SELECT * FROM search_history ORDER BY searchedAt DESC LIMIT 12")
  fun observeRecentSearches(): Flow<List<SearchHistoryEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertSearch(entry: SearchHistoryEntity)

  @Query(
    "DELETE FROM search_history WHERE `query` NOT IN (SELECT `query` FROM search_history ORDER BY searchedAt DESC LIMIT :maxKeep)"
  )
  suspend fun trimOldest(maxKeep: Int = 50)

  @Transaction
  suspend fun upsertAndTrim(entry: SearchHistoryEntity, maxKeep: Int = 50) {
    upsertSearch(entry)
    trimOldest(maxKeep)
  }

  @Query("DELETE FROM search_history")
  suspend fun clearHistory()
}

@Dao
interface FavoriteTrackDao {
  @Query("SELECT filePath FROM favorite_tracks")
  fun observeFavoritePaths(): Flow<List<String>>

  @Query("SELECT EXISTS(SELECT 1 FROM favorite_tracks WHERE filePath = :path)")
  suspend fun isFavorite(path: String): Boolean

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun addFavorite(item: FavoriteTrackEntity)

  @Query("DELETE FROM favorite_tracks WHERE filePath = :path")
  suspend fun removeFavorite(path: String)

  @Query("UPDATE favorite_tracks SET filePath = :newPath WHERE filePath = :oldPath")
  suspend fun updateFavoritePath(oldPath: String, newPath: String)
}

@Dao
interface SyncedFileDao {
  @Query("SELECT COUNT(*) FROM synced_files")
  fun observeSyncedCount(): Flow<Int>

  @Query("SELECT * FROM synced_files")
  suspend fun getAllSynced(): List<SyncedFileEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertSynced(item: SyncedFileEntity)

  @Query("DELETE FROM synced_files")
  suspend fun clearAll()
}

@Dao
interface TrashDao {
  @Query("SELECT * FROM trash_items ORDER BY trashedAtMs DESC")
  fun observeTrashItems(): Flow<List<TrashItemEntity>>

  @Query("SELECT * FROM trash_items")
  suspend fun getAllTrashItems(): List<TrashItemEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertTrashItem(item: TrashItemEntity): Long

  @Query("DELETE FROM trash_items WHERE id = :id")
  suspend fun deleteTrashItem(id: Long)

  @Query("DELETE FROM trash_items")
  suspend fun clearTrash()
}

@Dao
interface PinnedDao {
  @Query("SELECT * FROM pinned_items ORDER BY pinnedAtMs DESC")
  fun observePinnedItems(): Flow<List<PinnedItemEntity>>

  @Query("SELECT EXISTS(SELECT 1 FROM pinned_items WHERE absolutePath = :path)")
  suspend fun isPinned(path: String): Boolean

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun pinItem(item: PinnedItemEntity)

  @Query("DELETE FROM pinned_items WHERE absolutePath = :path")
  suspend fun unpinItem(path: String)

  @Query(
    "UPDATE pinned_items SET absolutePath = :newPath, name = :newName, relativePath = :newRelPath WHERE absolutePath = :oldPath"
  )
  suspend fun updatePinnedPath(oldPath: String, newPath: String, newName: String, newRelPath: String)
}

@Dao
interface IntentQueueDao {
  @Query("SELECT * FROM intent_queue ORDER BY queuedAtMs DESC")
  fun observeQueue(): Flow<List<IntentQueueEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertIntent(item: IntentQueueEntity): Long

  @Query("DELETE FROM intent_queue WHERE id = :id")
  suspend fun deleteById(id: Long)

  @Query("DELETE FROM intent_queue WHERE filePath = :path")
  suspend fun deleteByFilePath(path: String)

  @Query(
    "UPDATE intent_queue SET filePath = :newPath, fileName = :newName, relativePath = :newRelPath WHERE filePath = :oldPath"
  )
  suspend fun updateFilePath(oldPath: String, newPath: String, newName: String, newRelPath: String)

  @Query("DELETE FROM intent_queue")
  suspend fun clearAll()
}

@Dao
interface ChronoMemoryDao {
  @Query("SELECT * FROM chrono_memory ORDER BY recordedAtMs DESC LIMIT 120")
  fun observeMemories(): Flow<List<ChronoMemoryEntity>>

  @Query("SELECT * FROM chrono_memory WHERE filePath = :path ORDER BY recordedAtMs DESC LIMIT 15")
  fun observeMemoriesForFile(path: String): Flow<List<ChronoMemoryEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertMemory(entry: ChronoMemoryEntity): Long

  @Query(
    "DELETE FROM chrono_memory WHERE id NOT IN (SELECT id FROM chrono_memory ORDER BY recordedAtMs DESC LIMIT 120)"
  )
  suspend fun trimOldest()

  @Query("UPDATE chrono_memory SET filePath = :newPath, fileName = :newName, folderContext = :newFolderContext WHERE filePath = :oldPath")
  suspend fun updateFilePath(oldPath: String, newPath: String, newName: String, newFolderContext: String)

  @Query("DELETE FROM chrono_memory")
  suspend fun clearAll()
}

@Dao
interface SafeDropDao {
  @Query("SELECT * FROM safe_drop_items ORDER BY stagedAtMs DESC")
  fun observeSafeDropItems(): Flow<List<SafeDropEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertSafeDrop(item: SafeDropEntity)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertAllSafeDrop(items: List<SafeDropEntity>)

  @Query("DELETE FROM safe_drop_items WHERE filePath = :path")
  suspend fun removeByPath(path: String)

  @Query(
    "UPDATE safe_drop_items SET filePath = :newPath, fileName = :newName, relativePath = :newRelPath, parentRelativePath = :newParentRel WHERE filePath = :oldPath"
  )
  suspend fun updateFilePath(
    oldPath: String,
    newPath: String,
    newName: String,
    newRelPath: String,
    newParentRel: String,
  )

  @Query("DELETE FROM safe_drop_items")
  suspend fun clearAll()
}

@Dao
interface MediaBookmarkDao {
  @Query("SELECT * FROM media_bookmarks WHERE mediaPath = :mediaPath ORDER BY positionMs ASC")
  fun observeBookmarksForMedia(mediaPath: String): Flow<List<MediaBookmarkEntity>>

  @Query("SELECT * FROM media_bookmarks ORDER BY createdAtMs DESC LIMIT 200")
  fun observeAllBookmarks(): Flow<List<MediaBookmarkEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertBookmark(bookmark: MediaBookmarkEntity): Long

  @Query("UPDATE media_bookmarks SET mediaPath = :newPath, mediaName = :newName WHERE mediaPath = :oldPath")
  suspend fun updateMediaPath(oldPath: String, newPath: String, newName: String)

  @Query("DELETE FROM media_bookmarks WHERE id = :id")
  suspend fun deleteById(id: Long)
}

@Dao
interface FileTagNoteDao {
  @Query("SELECT * FROM file_tags_notes ORDER BY updatedAtMs DESC")
  fun observeAll(): Flow<List<FileTagNoteEntity>>

  @Query("SELECT * FROM file_tags_notes WHERE filePath = :path LIMIT 1")
  fun observeByPath(path: String): Flow<FileTagNoteEntity?>

  @Query("SELECT * FROM file_tags_notes")
  suspend fun getAll(): List<FileTagNoteEntity>

  @Query("SELECT * FROM file_tags_notes WHERE filePath = :path LIMIT 1")
  suspend fun getByPath(path: String): FileTagNoteEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(entry: FileTagNoteEntity)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertAll(entries: List<FileTagNoteEntity>)

  @Query("UPDATE file_tags_notes SET filePath = :newPath WHERE filePath = :oldPath")
  suspend fun updateFilePath(oldPath: String, newPath: String)

  @Query("DELETE FROM file_tags_notes WHERE filePath = :path")
  suspend fun deleteByPath(path: String)

  @Query("DELETE FROM file_tags_notes WHERE tagLabel = '' AND stickyNote = ''")
  suspend fun clearEmpty()
}



