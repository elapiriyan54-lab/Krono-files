package com.example.data.storage

import android.Manifest
import android.app.RecoverableSecurityException
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.data.local.ChronoMemoryEntity
import com.example.data.local.FileTagNoteEntity
import com.example.data.local.KronoDatabase
import com.example.data.local.NotificationEntity
import com.example.data.local.TrashItemEntity
import com.example.data.local.VaultItemEntity
import com.example.model.AudioTrackItem
import com.example.model.CategorySummary
import com.example.model.ChronosBucket
import com.example.model.DateFileSection
import com.example.model.DuplicateGroup
import com.example.model.FileCategory
import com.example.model.FileKind
import com.example.model.FolderSizeInfo
import com.example.model.GlanceMetadata
import com.example.model.KronoFileItem
import com.example.model.NotificationCategory
import com.example.model.NotificationSeverity
import com.example.model.SearchDateFilter
import com.example.model.SearchSizeFilter
import com.example.model.SearchSpecialFilter
import com.example.model.SearchTypeFilter
import com.example.model.StorageStats
import com.example.util.FormatUtils
import com.example.util.KronoCrypto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import java.util.ArrayDeque
import java.util.Calendar
import java.util.concurrent.ConcurrentHashMap
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlin.math.abs

class RenameNeedsConsentException(
  val intentSender: IntentSender,
  val fileItem: KronoFileItem,
  val newName: String,
) : Exception("System permission required to rename ${fileItem.name}")

class KronoStorageRepository(
  private val context: Context,
  private val database: KronoDatabase,
) {
  val sandboxRootDir: File = File(context.filesDir, "KronoStorage").apply { mkdirs() }
  val vaultDir: File = File(context.filesDir, "KronoSafeVault").apply { mkdirs() }
  val trashDir: File = File(context.filesDir, ".KronoTrash").apply { mkdirs() }
  private val audioMetadataCache = ConcurrentHashMap<String, AudioTrackItem>()
  private val glanceMetadataCache = ConcurrentHashMap<String, GlanceMetadata>()

  fun notifyMediaScanner(vararg paths: String) {
    val clean = paths.filter { it.isNotBlank() && !it.startsWith("content://") }.distinct().toTypedArray()
    if (clean.isNotEmpty()) {
      runCatching { MediaScannerConnection.scanFile(context, clean, null, null) }
    }
  }

  private fun collectScannablePaths(target: File, limit: Int = 500): List<String> {
    if (!target.exists()) return listOf(target.absolutePath)
    if (!target.isDirectory) return listOf(target.absolutePath)
    val children =
      target.walkTopDown()
        .filter { !it.isDirectory }
        .take(limit)
        .map { it.absolutePath }
        .toList()
    return children.ifEmpty { listOf(target.absolutePath) }
  }

  fun hasAllFilesAccess(): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      runCatching { Environment.isExternalStorageManager() }.getOrDefault(false)
    } else {
      ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE) ==
        PackageManager.PERMISSION_GRANTED
    }
  }

  private fun hasVisualMediaAccess(): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
      ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_IMAGES) == PackageManager.PERMISSION_GRANTED ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VIDEO) == PackageManager.PERMISSION_GRANTED ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED) == PackageManager.PERMISSION_GRANTED
    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_IMAGES) == PackageManager.PERMISSION_GRANTED ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VIDEO) == PackageManager.PERMISSION_GRANTED
    } else {
      ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
    }
  }

  fun hasMediaReadPermissions(): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_AUDIO) == PackageManager.PERMISSION_GRANTED ||
        hasVisualMediaAccess()
    } else {
      ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE) ==
        PackageManager.PERMISSION_GRANTED
    }
  }

  val isUsingExternalStorage: Boolean
    get() {
      if (!hasAllFilesAccess()) return false
      val ext = Environment.getExternalStorageDirectory()
      return ext.exists() && ext.canRead()
    }

  val hasMediaFallbackAccess: Boolean
    get() = !isUsingExternalStorage && hasMediaReadPermissions()

  val isUsingDeviceStorage: Boolean
    get() = isUsingExternalStorage || hasMediaReadPermissions()

  val rootDir: File
    get() =
      if (isUsingExternalStorage) Environment.getExternalStorageDirectory()
      else sandboxRootDir

  private fun isScannableDir(dir: File): Boolean {
    val name = dir.name
    if (name.startsWith(".")) return false
    val path = dir.absolutePath.replace('\\', '/')
    if (path.contains("/Android/data") || path.contains("/Android/obb")) return false
    return dir.canRead()
  }

  private fun queryMediaStoreFiles(): List<KronoFileItem> {
    val results = mutableListOf<KronoFileItem>()
    val cr = context.contentResolver

    data class MediaSourceSpec(
      val collection: Uri,
      val kind: FileKind,
      val defaultFolder: String,
      val checkPermission: Boolean,
    )

    val specs =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val visualPerm = hasVisualMediaAccess()
        listOf(
          MediaSourceSpec(
            android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            FileKind.IMAGE,
            "Pictures",
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_IMAGES) ==
              PackageManager.PERMISSION_GRANTED || visualPerm,
          ),
          MediaSourceSpec(
            android.provider.MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
            FileKind.VIDEO,
            "Movies",
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VIDEO) ==
              PackageManager.PERMISSION_GRANTED || visualPerm,
          ),
          MediaSourceSpec(
            android.provider.MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            FileKind.AUDIO,
            "Music",
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_AUDIO) ==
              PackageManager.PERMISSION_GRANTED,
          ),
        )
      } else {
        val granted =
          ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE) ==
            PackageManager.PERMISSION_GRANTED
        listOf(
          MediaSourceSpec(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, FileKind.IMAGE, "Pictures", granted),
          MediaSourceSpec(android.provider.MediaStore.Video.Media.EXTERNAL_CONTENT_URI, FileKind.VIDEO, "Movies", granted),
          MediaSourceSpec(android.provider.MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, FileKind.AUDIO, "Music", granted),
        )
      }

    val projection =
      arrayOf(
        android.provider.MediaStore.MediaColumns._ID,
        android.provider.MediaStore.MediaColumns.DISPLAY_NAME,
        android.provider.MediaStore.MediaColumns.SIZE,
        android.provider.MediaStore.MediaColumns.DATE_MODIFIED,
        android.provider.MediaStore.MediaColumns.RELATIVE_PATH,
        android.provider.MediaStore.MediaColumns.DATA,
      )

    for (spec in specs) {
      if (!spec.checkPermission) continue
      runCatching {
        cr.query(
          spec.collection,
          projection,
          null,
          null,
          "${android.provider.MediaStore.MediaColumns.DATE_MODIFIED} DESC",
        )?.use { cursor ->
          val idCol = cursor.getColumnIndex(android.provider.MediaStore.MediaColumns._ID)
          val nameCol = cursor.getColumnIndex(android.provider.MediaStore.MediaColumns.DISPLAY_NAME)
          val sizeCol = cursor.getColumnIndex(android.provider.MediaStore.MediaColumns.SIZE)
          val dateCol = cursor.getColumnIndex(android.provider.MediaStore.MediaColumns.DATE_MODIFIED)
          val relCol = cursor.getColumnIndex(android.provider.MediaStore.MediaColumns.RELATIVE_PATH)
          val dataCol = cursor.getColumnIndex(android.provider.MediaStore.MediaColumns.DATA)

          while (cursor.moveToNext() && results.size < 4000) {
            val id = if (idCol >= 0) cursor.getLong(idCol) else continue
            val name = if (nameCol >= 0) cursor.getString(nameCol) ?: "media_$id" else "media_$id"
            val size = if (sizeCol >= 0) cursor.getLong(sizeCol).coerceAtLeast(0L) else 0L
            val modSec = if (dateCol >= 0) cursor.getLong(dateCol) else 0L
            val relDir =
              (if (relCol >= 0) cursor.getString(relCol) else null)
                ?.trim('/')
                ?.takeIf { it.isNotBlank() }
                ?: spec.defaultFolder
            val rawPath = if (dataCol >= 0) cursor.getString(dataCol) else null
            val contentUri = android.content.ContentUris.withAppendedId(spec.collection, id).toString()
            val absPath = rawPath?.takeIf { it.isNotBlank() } ?: contentUri
            val relPath = "$relDir/$name"
            val ext = name.substringAfterLast('.', "").lowercase()
            results.add(
              KronoFileItem(
                id = contentUri,
                name = name,
                absolutePath = absPath,
                relativePath = relPath,
                parentRelativePath = relDir,
                isDirectory = false,
                sizeBytes = size,
                lastModifiedMs = if (modSec > 0L) modSec * 1000L else System.currentTimeMillis(),
                extension = ext,
                kind = if (ext.isNotEmpty()) classifyExtension(ext).takeIf { it != FileKind.OTHER } ?: spec.kind else spec.kind,
                childCount = 0,
                contentUri = contentUri,
              )
            )
          }
        }
      }
    }
    return results
  }

  private suspend fun bfsScanFiles(root: File, limit: Int = 12000): List<KronoFileItem> {
    val results = mutableListOf<KronoFileItem>()
    val seen = HashSet<String>()
    val queue = ArrayDeque<File>()
    queue.add(root)
    val priorityOrder = setOf("dcim", "pictures", "music", "movies", "download", "downloads", "documents")

    while (queue.isNotEmpty() && results.size < limit) {
      currentCoroutineContext().ensureActive()
      val dir = queue.removeFirst()
      val children = dir.listFiles()?.toList().orEmpty()
      val (dirs, files) = children.partition { it.isDirectory }
      val sortedFiles = files.sortedByDescending { it.lastModified() }
      for (f in sortedFiles) {
        if (results.size >= limit) break
        if (!f.name.startsWith(".") && seen.add(f.absolutePath)) {
          results.add(toFileItem(f, root))
        }
      }
      val sortedDirs =
        if (dir == root) {
          dirs.sortedBy { d -> if (d.name.lowercase() in priorityOrder) 0 else 1 }
        } else dirs
      for (sub in sortedDirs) {
        if (isScannableDir(sub)) queue.add(sub)
      }
    }
    return results
  }

  suspend fun listDirectory(relativePath: String): List<KronoFileItem> =
    withContext(Dispatchers.IO) {
      if (hasMediaFallbackAccess) {
        val mediaItems = queryMediaStoreFiles()
        val clean = relativePath.trim('/')
        val sandboxDir = if (clean.isEmpty()) sandboxRootDir else File(sandboxRootDir, clean)
        val sandboxCanonical = sandboxRootDir.canonicalPath
        val sandboxPrefix = if (sandboxCanonical.endsWith(File.separator)) sandboxCanonical else "$sandboxCanonical${File.separator}"
        val sandboxChildren =
          if (sandboxDir.exists() && sandboxDir.isDirectory &&
            (sandboxDir.canonicalPath == sandboxCanonical || sandboxDir.canonicalPath.startsWith(sandboxPrefix))
          ) {
            sandboxDir.listFiles()?.toList().orEmpty()
              .filter { if (it.isDirectory) isScannableDir(it) else !it.name.startsWith(".") }
              .map { toFileItem(it, sandboxRootDir) }
          } else emptyList()

        if (clean.isEmpty()) {
          val groupedTop =
            mediaItems.groupBy { item ->
              item.parentRelativePath.substringBefore('/').ifBlank { "Media" }
            }
          val virtualTop =
            groupedTop.entries.map { (folderName, itemsInFolder) ->
              KronoFileItem(
                id = "virtual_$folderName",
                name = folderName,
                absolutePath = File(Environment.getExternalStorageDirectory(), folderName).absolutePath,
                relativePath = folderName,
                parentRelativePath = "",
                isDirectory = true,
                sizeBytes = 0L,
                lastModifiedMs = itemsInFolder.maxOfOrNull { it.lastModifiedMs } ?: System.currentTimeMillis(),
                extension = "",
                kind = FileKind.FOLDER,
                childCount = itemsInFolder.size,
              )
            }
          val mergedByRel = LinkedHashMap<String, KronoFileItem>()
          virtualTop.forEach { mergedByRel[it.relativePath.lowercase()] = it }
          sandboxChildren.forEach { item ->
            val key = item.relativePath.lowercase()
            val existing = mergedByRel[key]
            if (existing != null && existing.isDirectory && item.isDirectory) {
              mergedByRel[key] =
                existing.copy(
                  childCount = existing.childCount + item.childCount,
                  lastModifiedMs = maxOf(existing.lastModifiedMs, item.lastModifiedMs),
                )
            } else {
              mergedByRel[item.id] = item
            }
          }
          return@withContext mergedByRel.values.sortedWith(
            compareBy<KronoFileItem> { !it.isDirectory }.thenBy { it.name.lowercase() }
          )
        } else {
          val matchingSubfolders =
            mediaItems
              .filter { it.parentRelativePath.startsWith("$clean/", ignoreCase = true) }
              .map { item ->
                val remainder = item.parentRelativePath.drop(clean.length + 1)
                remainder.substringBefore('/')
              }
              .filter { it.isNotBlank() }
              .distinctBy { it.lowercase() }
              .map { subName ->
                val subRel = "$clean/$subName"
                val count = mediaItems.count {
                  it.parentRelativePath.equals(subRel, ignoreCase = true) ||
                    it.parentRelativePath.startsWith("$subRel/", ignoreCase = true)
                }
                KronoFileItem(
                  id = "virtual_$subRel",
                  name = subName,
                  absolutePath = File(Environment.getExternalStorageDirectory(), subRel).absolutePath,
                  relativePath = subRel,
                  parentRelativePath = clean,
                  isDirectory = true,
                  sizeBytes = 0L,
                  lastModifiedMs = System.currentTimeMillis(),
                  extension = "",
                  kind = FileKind.FOLDER,
                  childCount = count,
                )
              }
          val directMedia =
            mediaItems.filter { item ->
              item.parentRelativePath.equals(clean, ignoreCase = true)
            }
          val merged = LinkedHashMap<String, KronoFileItem>()
          matchingSubfolders.forEach { merged["dir_${it.relativePath.lowercase()}"] = it }
          sandboxChildren.filter { it.isDirectory }.forEach { sub ->
            val k = "dir_${sub.relativePath.lowercase()}"
            val existing = merged[k]
            merged[k] =
              if (existing != null) existing.copy(childCount = existing.childCount + sub.childCount)
              else sub
          }
          (directMedia + sandboxChildren.filter { !it.isDirectory }).forEach { f ->
            merged[f.id] = f
          }
          return@withContext merged.values.sortedWith(
            compareBy<KronoFileItem> { !it.isDirectory }.thenBy { it.name.lowercase() }
          )
        }
      }

      val dir = resolveRelativeDir(relativePath)
      val children =
        dir.listFiles()?.toList().orEmpty()
          .filter { if (it.isDirectory) isScannableDir(it) else !it.name.startsWith(".") }
      children.map { toFileItem(it) }
    }

  suspend fun listAllFilesRecursive(): List<KronoFileItem> =
    withContext(Dispatchers.IO) {
      if (isUsingExternalStorage) {
        return@withContext bfsScanFiles(rootDir, limit = 12000)
      }

      if (hasMediaFallbackAccess) {
        val media = queryMediaStoreFiles()
        val sandboxFiles = bfsScanFiles(sandboxRootDir, limit = 5000)
        return@withContext (media + sandboxFiles).distinctBy { it.id }
      }

      bfsScanFiles(sandboxRootDir, limit = 5000)
    }

  suspend fun listAllFoldersRecursive(): List<KronoFileItem> =
    withContext(Dispatchers.IO) {
      val activeRoot = rootDir
      val rootLabel =
        when {
          isUsingExternalStorage -> "Device Storage"
          hasMediaFallbackAccess -> "Device Media & Docs"
          else -> "App Sandbox"
        }
      val rootItem =
        KronoFileItem(
          id = "",
          name = rootLabel,
          absolutePath = activeRoot.absolutePath,
          relativePath = "",
          parentRelativePath = "",
          isDirectory = true,
          sizeBytes = 0L,
          lastModifiedMs = activeRoot.lastModified(),
          extension = "",
          kind = FileKind.FOLDER,
          childCount = activeRoot.listFiles()?.size ?: 0,
        )
      val priorityOrder = setOf("dcim", "pictures", "music", "movies", "download", "downloads", "documents", "archives")
      val localSubs =
        activeRoot
          .walkTopDown()
          .maxDepth(4)
          .onEnter { dir -> dir == activeRoot || isScannableDir(dir) }
          .filter { it != activeRoot && it.isDirectory }
          .map { toFileItem(it, activeRoot) }
          .toList()
          .sortedWith(
            compareBy<KronoFileItem> { item ->
              val top = item.relativePath.substringBefore('/').lowercase()
              if (top in priorityOrder) 0 else 1
            }.thenBy { it.relativePath.lowercase() }
          )
          .take(400)
      listOf(rootItem) + localSubs
    }

  private fun isDownloadsPath(relPath: String): Boolean {
    val lower = relPath.lowercase()
    return lower.startsWith("downloads/") || lower.startsWith("download/") || lower == "downloads" || lower == "download"
  }

  suspend fun getFilesForCategory(category: FileCategory): List<KronoFileItem> =
    withContext(Dispatchers.IO) {
      val all = listAllFilesRecursive()
      when (category) {
        FileCategory.PHOTOS -> all.filter { it.kind == FileKind.IMAGE }
        FileCategory.VIDEOS -> all.filter { it.kind == FileKind.VIDEO }
        FileCategory.AUDIO -> all.filter { it.kind == FileKind.AUDIO }
        FileCategory.DOCUMENTS ->
          all.filter {
            it.kind in setOf(FileKind.PDF, FileKind.DOCX, FileKind.XLSX, FileKind.CODE, FileKind.TEXT)
          }
        FileCategory.DOWNLOADS -> all.filter { isDownloadsPath(it.relativePath) }
        FileCategory.APKS -> all.filter { it.kind == FileKind.APK }
        FileCategory.ARCHIVES -> all.filter { it.kind == FileKind.ARCHIVE }
      }
    }

  suspend fun computeStorageStats(preScannedFiles: List<KronoFileItem>? = null): StorageStats =
    withContext(Dispatchers.IO) {
      val statPath =
        if (isUsingDeviceStorage) Environment.getExternalStorageDirectory().path
        else sandboxRootDir.apply { if (!exists()) mkdirs() }.path
      val stat = StatFs(statPath)
      val totalBytes = stat.totalBytes
      val freeBytes = stat.availableBytes
      val usedBytes = (totalBytes - freeBytes).coerceAtLeast(0L)

      val allFiles = preScannedFiles ?: listAllFilesRecursive()
      val kronoManaged = allFiles.sumOf { it.sizeBytes }

      val summaries =
        FileCategory.entries.associateWith { cat ->
          val items =
            when (cat) {
              FileCategory.PHOTOS -> allFiles.filter { it.kind == FileKind.IMAGE }
              FileCategory.VIDEOS -> allFiles.filter { it.kind == FileKind.VIDEO }
              FileCategory.AUDIO -> allFiles.filter { it.kind == FileKind.AUDIO }
              FileCategory.DOCUMENTS ->
                allFiles.filter {
                  it.kind in setOf(FileKind.PDF, FileKind.DOCX, FileKind.XLSX, FileKind.CODE, FileKind.TEXT)
                }
              FileCategory.DOWNLOADS -> allFiles.filter { isDownloadsPath(it.relativePath) }
              FileCategory.APKS -> allFiles.filter { it.kind == FileKind.APK }
              FileCategory.ARCHIVES -> allFiles.filter { it.kind == FileKind.ARCHIVE }
            }
          CategorySummary(cat, items.size, items.sumOf { it.sizeBytes })
        }

      StorageStats(
        totalBytes = totalBytes,
        usedBytes = usedBytes,
        freeBytes = freeBytes,
        kronoManagedBytes = kronoManaged,
        categorySummaries = summaries,
      )
    }

  suspend fun createFolder(parentRelativePath: String, folderName: String): Result<KronoFileItem> =
    withContext(Dispatchers.IO) {
      runCatching {
        val clean = sanitizeFileName(folderName)
        require(clean.isNotBlank()) { "Folder name cannot be empty" }
        val parent = resolveRelativeDir(parentRelativePath)
        val target = File(parent, clean)
        require(!target.exists()) { "A folder named '$clean' already exists" }
        target.mkdirs()
        notifyMediaScanner(target.absolutePath)
        toFileItem(target)
      }
    }

  suspend fun renameFile(file: KronoFileItem, newName: String): Result<KronoFileItem> =
    withContext(Dispatchers.IO) {
      runCatching {
        val clean = sanitizeFileName(newName)
        require(clean.isNotBlank()) { "Name cannot be empty" }
        require(clean != "." && clean != "..") { "Invalid name" }
        if (clean == file.name) return@runCatching file

        val src = File(file.absolutePath)
        val hasDirectFile = src.exists() && (src.canWrite() || src.parentFile?.canWrite() == true)
        val renamedItem =
          if (hasDirectFile) {
            val parent = src.parentFile ?: error("Parent folder unavailable")
            val dst = File(parent, clean)
            val isCaseOnlyRename = src.name.equals(clean, ignoreCase = true) && src.name != clean
            if (isCaseOnlyRename) {
              val tmp = uniqueTarget(parent, ".krono_tmp_${System.currentTimeMillis()}_$clean")
              check(src.renameTo(tmp)) { "Unable to rename file" }
              if (!tmp.renameTo(dst)) {
                runCatching { tmp.renameTo(src) }
                error("Unable to complete case-only rename")
              }
            } else {
              require(!dst.exists()) { "'$clean' already exists" }
              check(src.renameTo(dst)) { "Unable to rename file" }
            }
            notifyMediaScanner(src.absolutePath, dst.absolutePath)
            toFileItem(dst).copy(contentUri = file.contentUri)
          } else if (!file.contentUri.isNullOrBlank()) {
            val uri = Uri.parse(file.contentUri)
            val values =
              ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, clean)
              }
            try {
              val updated = context.contentResolver.update(uri, values, null, null)
              check(updated > 0) { "Unable to rename media item on storage" }
            } catch (sec: SecurityException) {
              if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val pi = MediaStore.createWriteRequest(context.contentResolver, listOf(uri))
                throw RenameNeedsConsentException(pi.intentSender, file, clean)
              } else if (Build.VERSION.SDK_INT == Build.VERSION_CODES.Q && sec is RecoverableSecurityException) {
                throw RenameNeedsConsentException(sec.userAction.actionIntent.intentSender, file, clean)
              } else {
                throw sec
              }
            }
            val newRel =
              if (file.parentRelativePath.isBlank()) clean else "${file.parentRelativePath}/$clean"
            val newAbs =
              if (file.absolutePath.startsWith("content://")) file.contentUri
              else File(File(file.absolutePath).parentFile ?: rootDir, clean).absolutePath
            val ext = clean.substringAfterLast('.', "").lowercase()
            file.copy(
              name = clean,
              absolutePath = newAbs,
              relativePath = newRel,
              extension = ext,
              kind = classifyExtension(ext).takeIf { it != FileKind.OTHER } ?: file.kind,
              lastModifiedMs = System.currentTimeMillis(),
            )
          } else {
            error("Storage permission does not allow renaming this item")
          }

        val newTitle = renamedItem.name.substringBeforeLast('.', renamedItem.name)
        val newParentRel = renamedItem.parentRelativePath.ifBlank { "Storage Root" }
        runCatching {
          database.playlistDao().updateTrackPath(file.absolutePath, renamedItem.absolutePath, newTitle)
          database.favoriteTrackDao().updateFavoritePath(file.absolutePath, renamedItem.absolutePath)
          database.pinnedDao().updatePinnedPath(
            oldPath = file.absolutePath,
            newPath = renamedItem.absolutePath,
            newName = renamedItem.name,
            newRelPath = renamedItem.relativePath,
          )
          database.intentQueueDao().updateFilePath(
            oldPath = file.absolutePath,
            newPath = renamedItem.absolutePath,
            newName = renamedItem.name,
            newRelPath = renamedItem.relativePath,
          )
          database.safeDropDao().updateFilePath(
            oldPath = file.absolutePath,
            newPath = renamedItem.absolutePath,
            newName = renamedItem.name,
            newRelPath = renamedItem.relativePath,
            newParentRel = renamedItem.parentRelativePath,
          )
          database.mediaBookmarkDao().updateMediaPath(
            oldPath = file.absolutePath,
            newPath = renamedItem.absolutePath,
            newName = renamedItem.name,
          )
          database.chronoMemoryDao().updateFilePath(
            oldPath = file.absolutePath,
            newPath = renamedItem.absolutePath,
            newName = renamedItem.name,
            newFolderContext = newParentRel,
          )
          database.fileTagNoteDao().updateFilePath(file.absolutePath, renamedItem.absolutePath)
        }
        audioMetadataCache.keys.filter { it.startsWith("${file.absolutePath}|") }.forEach {
          audioMetadataCache.remove(it)
        }
        glanceMetadataCache.remove(file.absolutePath)
        renamedItem
      }
    }

  suspend fun moveToTrash(items: List<KronoFileItem>): Int =
    withContext(Dispatchers.IO) {
      var movedCount = 0
      val scanTargets = mutableListOf<String>()
      val protectedCanonicals = setOf(trashDir.canonicalPath, vaultDir.canonicalPath, sandboxRootDir.canonicalPath)
      for (item in items) {
        val src = File(item.absolutePath)
        val srcCanonical = runCatching { src.canonicalPath }.getOrNull()
        if (srcCanonical != null && srcCanonical in protectedCanonicals) continue
        val trashTarget = uniqueTarget(trashDir, "${System.currentTimeMillis()}_${item.name}")
        var stored = false
        var actualSize = item.sizeBytes

        if (src.exists() && src.canRead()) {
          actualSize = if (src.isDirectory) src.walkTopDown().filter { !it.isDirectory }.sumOf { it.length() } else src.length()
          val prePaths = collectScannablePaths(src)
          val renamed = src.renameTo(trashTarget)
          if (renamed) {
            stored = true
            scanTargets.addAll(prePaths)
          } else if (src.copyRecursively(trashTarget, overwrite = true)) {
            if (src.deleteRecursively()) {
              stored = true
              scanTargets.addAll(prePaths)
            } else {
              runCatching { trashTarget.deleteRecursively() }
            }
          }
        }
        if (!stored && !item.contentUri.isNullOrBlank() && !item.isDirectory) {
          val copied =
            runCatching {
              openItemInputStream(item)?.use { input ->
                FileOutputStream(trashTarget).use { output -> input.copyTo(output) }
              } ?: error("Source stream unavailable")
            }.isSuccess
          if (copied && trashTarget.exists()) {
            actualSize = trashTarget.length()
            val deletedRows =
              runCatching { context.contentResolver.delete(Uri.parse(item.contentUri), null, null) }.getOrDefault(0)
            if (deletedRows > 0) {
              stored = true
            } else {
              runCatching { trashTarget.delete() }
            }
          } else {
            runCatching { trashTarget.delete() }
          }
        }

        if (stored) {
          database.trashDao().insertTrashItem(
            TrashItemEntity(
              fileName = item.name,
              trashFilePath = trashTarget.absolutePath,
              originalAbsolutePath = item.absolutePath,
              originalRelativePath = item.relativePath,
              isDirectory = item.isDirectory,
              extension = item.extension,
              kindName = item.kind.name,
              sizeBytes = actualSize,
            )
          )
          runCatching {
            database.pinnedDao().unpinItem(item.absolutePath)
            database.safeDropDao().removeByPath(item.absolutePath)
            database.intentQueueDao().deleteByFilePath(item.absolutePath)
            database.fileTagNoteDao().deleteByPath(item.absolutePath)
          }
          glanceMetadataCache.remove(item.absolutePath)
          audioMetadataCache.keys.filter { it.startsWith("${item.absolutePath}|") }.forEach {
            audioMetadataCache.remove(it)
          }
          movedCount++
        }
      }
      if (scanTargets.isNotEmpty()) notifyMediaScanner(*scanTargets.toTypedArray())
      movedCount
    }

  suspend fun restoreTrashItem(item: TrashItemEntity): Result<KronoFileItem> =
    withContext(Dispatchers.IO) {
      runCatching {
        val src = File(item.trashFilePath)
        require(src.exists()) { "Trashed item no longer exists on disk" }
        val originalFile = File(item.originalAbsolutePath)
        val destDir =
          originalFile.parentFile?.takeIf {
            (it.exists() || it.mkdirs()) && it.canWrite()
          } ?: resolveRelativeDir(item.originalRelativePath.substringBeforeLast('/', "Downloads").let {
            if (it == item.originalRelativePath) "Downloads" else it
          })
        val dst = uniqueTarget(destDir, item.fileName)
        if (!src.renameTo(dst)) {
          val copied = src.copyRecursively(dst, overwrite = true)
          check(copied) { "Unable to restore file from Trash" }
          src.deleteRecursively()
        }
        database.trashDao().deleteTrashItem(item.id)
        notifyMediaScanner(*collectScannablePaths(dst).toTypedArray())
        toFileItem(dst)
      }
    }

  suspend fun deleteTrashPermanently(item: TrashItemEntity) =
    withContext(Dispatchers.IO) {
      runCatching { File(item.trashFilePath).deleteRecursively() }
      database.trashDao().deleteTrashItem(item.id)
    }

  suspend fun emptyTrash(): Int =
    withContext(Dispatchers.IO) {
      val all = database.trashDao().getAllTrashItems()
      all.forEach { runCatching { File(it.trashFilePath).deleteRecursively() } }
      database.trashDao().clearTrash()
      all.size
    }

  suspend fun moveFile(file: KronoFileItem, targetFolderRelativePath: String): Result<KronoFileItem> =
    withContext(Dispatchers.IO) {
      runCatching {
        val src = File(file.absolutePath)
        require(src.exists()) { "Source item does not exist" }
        val srcCanonical = src.canonicalPath
        val protectedCanonicals = setOf(trashDir.canonicalPath, vaultDir.canonicalPath, sandboxRootDir.canonicalPath)
        require(srcCanonical !in protectedCanonicals) { "Cannot move protected system directory" }

        val destDir = resolveRelativeDir(targetFolderRelativePath)
        val destCanonical = destDir.canonicalPath
        if (src.isDirectory) {
          val srcPrefix = if (srcCanonical.endsWith(File.separator)) srcCanonical else "$srcCanonical${File.separator}"
          require(destCanonical != srcCanonical && !destCanonical.startsWith(srcPrefix)) {
            "Cannot move a folder into itself"
          }
        }

        val oldScanPaths = collectScannablePaths(src)
        val dst = uniqueTarget(destDir, src.name)
        if (!src.renameTo(dst)) {
          val copied = src.copyRecursively(dst, overwrite = true)
          if (!copied) {
            runCatching { dst.deleteRecursively() }
            error("Unable to copy file to destination")
          }
          check(src.deleteRecursively()) { "Moved copy created, but could not remove original file" }
        }
        val movedItem = toFileItem(dst)
        val newTitle = movedItem.name.substringBeforeLast('.', movedItem.name)
        runCatching {
          database.playlistDao().updateTrackPath(file.absolutePath, movedItem.absolutePath, newTitle)
          database.favoriteTrackDao().updateFavoritePath(file.absolutePath, movedItem.absolutePath)
          database.pinnedDao().updatePinnedPath(
            oldPath = file.absolutePath,
            newPath = movedItem.absolutePath,
            newName = movedItem.name,
            newRelPath = movedItem.relativePath,
          )
          database.intentQueueDao().updateFilePath(
            oldPath = file.absolutePath,
            newPath = movedItem.absolutePath,
            newName = movedItem.name,
            newRelPath = movedItem.relativePath,
          )
          database.safeDropDao().updateFilePath(
            oldPath = file.absolutePath,
            newPath = movedItem.absolutePath,
            newName = movedItem.name,
            newRelPath = movedItem.relativePath,
            newParentRel = movedItem.parentRelativePath,
          )
          database.mediaBookmarkDao().updateMediaPath(
            oldPath = file.absolutePath,
            newPath = movedItem.absolutePath,
            newName = movedItem.name,
          )
          database.chronoMemoryDao().updateFilePath(
            oldPath = file.absolutePath,
            newPath = movedItem.absolutePath,
            newName = movedItem.name,
            newFolderContext = movedItem.parentRelativePath.ifBlank { "Storage Root" },
          )
          database.fileTagNoteDao().updateFilePath(file.absolutePath, movedItem.absolutePath)
        }
        audioMetadataCache.keys.filter { it.startsWith("${file.absolutePath}|") }.forEach {
          audioMetadataCache.remove(it)
        }
        glanceMetadataCache.remove(file.absolutePath)

        val newScanPaths = collectScannablePaths(dst)
        notifyMediaScanner(*(oldScanPaths + newScanPaths).toTypedArray())
        movedItem
      }
    }

  suspend fun copyFile(file: KronoFileItem, targetFolderRelativePath: String): Result<KronoFileItem> =
    withContext(Dispatchers.IO) {
      runCatching {
        val src = File(file.absolutePath)
        val destDir = resolveRelativeDir(targetFolderRelativePath)
        if (src.exists() && src.isDirectory) {
          val srcCanonical = src.canonicalPath
          val destCanonical = destDir.canonicalPath
          val srcPrefix = if (srcCanonical.endsWith(File.separator)) srcCanonical else "$srcCanonical${File.separator}"
          require(destCanonical != srcCanonical && !destCanonical.startsWith(srcPrefix)) {
            "Cannot copy a folder into itself"
          }
        }
        val dst = uniqueTarget(destDir, file.name)
        if (src.exists() && src.canRead()) {
          val copied = src.copyRecursively(dst, overwrite = true)
          if (!copied) {
            runCatching { dst.deleteRecursively() }
            error("Unable to copy file to destination")
          }
        } else {
          try {
            openItemInputStream(file)?.use { input ->
              FileOutputStream(dst).use { output -> input.copyTo(output) }
            } ?: error("Unable to read source file for copying")
          } catch (t: Throwable) {
            runCatching { dst.delete() }
            throw t
          }
        }
        notifyMediaScanner(*collectScannablePaths(dst).toTypedArray())
        toFileItem(dst)
      }
    }

  suspend fun deleteFiles(paths: List<String>): Int =
    withContext(Dispatchers.IO) {
      var deleted = 0
      val scanTargets = mutableListOf<String>()
      for (path in paths) {
        var didDelete = false
        if (path.startsWith("content://")) {
          val rows = runCatching { context.contentResolver.delete(Uri.parse(path), null, null) }.getOrDefault(0)
          if (rows > 0) didDelete = true
        } else {
          val f = File(path)
          val preDeletePaths = if (f.exists()) collectScannablePaths(f) else emptyList()
          if (f.exists() && f.deleteRecursively()) {
            didDelete = true
            scanTargets.addAll(preDeletePaths)
          }
        }
        if (didDelete) {
          deleted++
          runCatching {
            database.pinnedDao().unpinItem(path)
            database.safeDropDao().removeByPath(path)
            database.intentQueueDao().deleteByFilePath(path)
            database.favoriteTrackDao().removeFavorite(path)
            database.playlistDao().removeTracksByFilePath(path)
            database.fileTagNoteDao().deleteByPath(path)
          }
          glanceMetadataCache.remove(path)
          audioMetadataCache.keys.filter { it.startsWith("$path|") }.forEach {
            audioMetadataCache.remove(it)
          }
        }
      }
      if (scanTargets.isNotEmpty()) notifyMediaScanner(*scanTargets.toTypedArray())
      deleted
    }

  private fun openItemInputStream(item: KronoFileItem): InputStream? {
    val file = File(item.absolutePath)
    if (file.exists() && file.canRead() && !file.isDirectory) {
      return runCatching { FileInputStream(file) }.getOrNull()
    }
    if (!item.contentUri.isNullOrBlank()) {
      return runCatching { context.contentResolver.openInputStream(Uri.parse(item.contentUri)) }.getOrNull()
    }
    return null
  }

  suspend fun compressToZip(items: List<KronoFileItem>, zipName: String, targetFolderRel: String): Result<KronoFileItem> =
    withContext(Dispatchers.IO) {
      runCatching {
        require(items.isNotEmpty()) { "Select at least one file or folder to compress" }
        val clean = sanitizeFileName(zipName).let { if (it.endsWith(".zip", true)) it else "$it.zip" }
        val destDir = resolveRelativeDir(targetFolderRel)
        val zipFile = uniqueTarget(destDir, clean)
        val tmpZip = File(destDir, ".zip_tmp_${System.nanoTime()}_${zipFile.name}")
        val usedEntryNames = hashSetOf<String>()

        fun uniqueZipEntryName(rawName: String): String {
          val normalized = rawName.replace('\\', '/').trimStart('/')
          if (usedEntryNames.add(normalized)) return normalized
          val dir = normalized.substringBeforeLast('/', "")
          val filePart = normalized.substringAfterLast('/')
          val dot = filePart.lastIndexOf('.')
          val base = if (dot > 0) filePart.substring(0, dot) else filePart
          val ext = if (dot > 0) filePart.substring(dot) else ""
          var idx = 1
          while (true) {
            val candidateFile = "${base}_$idx$ext"
            val candidate = if (dir.isEmpty()) candidateFile else "$dir/$candidateFile"
            if (usedEntryNames.add(candidate)) return candidate
            idx++
          }
        }

        var entryCount = 0
        try {
          ZipOutputStream(FileOutputStream(tmpZip)).use { zos ->
            for (item in items) {
              currentCoroutineContext().ensureActive()
              val file = File(item.absolutePath)
              if (file.exists() && file.isDirectory) {
                file.walkTopDown().filter { !it.isDirectory }.forEach { child ->
                  val rel = child.relativeTo(file.parentFile ?: file).path.replace(File.separatorChar, '/')
                  val entryName = uniqueZipEntryName(rel)
                  zos.putNextEntry(ZipEntry(entryName))
                  FileInputStream(child).use { it.copyTo(zos) }
                  zos.closeEntry()
                  entryCount++
                }
              } else {
                openItemInputStream(item)?.use { input ->
                  val entryName = uniqueZipEntryName(item.name.ifBlank { "file" })
                  zos.putNextEntry(ZipEntry(entryName))
                  input.copyTo(zos)
                  zos.closeEntry()
                  entryCount++
                }
              }
            }
          }
          require(entryCount > 0) { "No readable files found to compress" }
          if (!tmpZip.renameTo(zipFile)) {
            tmpZip.copyTo(zipFile, overwrite = true)
            tmpZip.delete()
          }
          notifyMediaScanner(zipFile.absolutePath)
          toFileItem(zipFile)
        } catch (t: Throwable) {
          runCatching { tmpZip.delete() }
          runCatching { if (zipFile.exists() && zipFile.length() == 0L) zipFile.delete() }
          throw t
        }
      }
    }

  suspend fun extractArchive(archiveFile: KronoFileItem): Result<KronoFileItem> =
    withContext(Dispatchers.IO) {
      runCatching {
        val src = File(archiveFile.absolutePath)
        val ext = archiveFile.extension.ifBlank { src.extension }.lowercase()
        require(ext == "zip" || ext == "rar") {
          if (ext in setOf("7z", "tar", "gz")) {
            "Formats .7z, .tar, and .gz require external extraction tools; offline extraction supports .zip and standard .rar."
          } else {
            "Supported offline formats: .zip and standard .rar"
          }
        }
        val parentDir =
          src.parentFile?.takeIf { it.exists() && it.canWrite() }
            ?: resolveRelativeDir("Archives")
        val baseName = archiveFile.name.substringBeforeLast('.', archiveFile.name)
        val outDir = uniqueTarget(parentDir, baseName).apply { mkdirs() }
        try {
          if (ext == "rar") {
            val tempRar =
              if (src.exists() && src.canRead()) null
              else File(context.cacheDir, "rar_extract_${System.currentTimeMillis()}.rar").also { tmp ->
                openItemInputStream(archiveFile)?.use { input ->
                  FileOutputStream(tmp).use { output -> input.copyTo(output) }
                } ?: error("Unable to read RAR archive")
              }
            try {
              val ok = OfficeDocEngine.extractRar(tempRar ?: src, outDir)
              check(ok) { "Unable to extract RAR archive (solid/RAR5 or encrypted headers unsupported)." }
            } finally {
              tempRar?.delete()
            }
          } else {
            val outCanonical = outDir.canonicalPath
            val outPrefix = if (outCanonical.endsWith(File.separator)) outCanonical else "$outCanonical${File.separator}"
            val stream = openItemInputStream(archiveFile) ?: error("Unable to open ZIP archive")
            val buffer = ByteArray(16 * 1024)
            var entryCount = 0
            var totalBytes = 0L
            ZipInputStream(stream).use { zis ->
              var entry = zis.nextEntry
              while (entry != null) {
                currentCoroutineContext().ensureActive()
                entryCount++
                require(entryCount <= MAX_ARCHIVE_ENTRIES) {
                  "Archive exceeds maximum safe entry count ($MAX_ARCHIVE_ENTRIES)"
                }
                val cleanEntryName = entry.name.replace('\\', '/').trimStart('/')
                if (cleanEntryName.isNotEmpty()) {
                  val outFile = File(outDir, cleanEntryName)
                  val outFileCanonical = outFile.canonicalPath
                  // Strict Zip-slip boundary check with directory separator
                  require(outFileCanonical == outCanonical || outFileCanonical.startsWith(outPrefix)) {
                    "Invalid archive path"
                  }
                  if (entry.isDirectory) {
                    outFile.mkdirs()
                  } else {
                    outFile.parentFile?.mkdirs()
                    FileOutputStream(outFile).use { fos ->
                      var read = zis.read(buffer)
                      while (read != -1) {
                        totalBytes += read
                        require(totalBytes <= MAX_ARCHIVE_TOTAL_BYTES) {
                          "Archive exceeds maximum safe uncompressed size limit"
                        }
                        fos.write(buffer, 0, read)
                        read = zis.read(buffer)
                      }
                    }
                  }
                }
                zis.closeEntry()
                entry = zis.nextEntry
              }
            }
          }
          notifyMediaScanner(*collectScannablePaths(outDir).toTypedArray())
          toFileItem(outDir)
        } catch (t: Throwable) {
          runCatching { outDir.deleteRecursively() }
          throw t
        }
      }
    }

  suspend fun importUriToStorage(uri: Uri, targetSubfolder: String? = null): Result<KronoFileItem> =
    withContext(Dispatchers.IO) {
      runCatching {
        val name = queryDisplayName(uri) ?: "imported_${System.currentTimeMillis()}"
        val mime = context.contentResolver.getType(uri).orEmpty()
        val folderRel =
          targetSubfolder
            ?: when {
              mime.startsWith("image/") -> "Pictures"
              mime.startsWith("video/") -> "Movies"
              mime.startsWith("audio/") -> "Music"
              mime.contains("pdf") || mime.contains("text") || mime.contains("document") -> "Documents"
              else -> "Downloads"
            }
        val destDir = resolveRelativeDir(folderRel)
        val dst = uniqueTarget(destDir, sanitizeFileName(name))
        context.contentResolver.openInputStream(uri)?.use { input ->
          FileOutputStream(dst).use { output -> input.copyTo(output) }
        } ?: error("Unable to open selected file")

        notifyMediaScanner(dst.absolutePath)
        toFileItem(dst)
      }
    }

  suspend fun lockFileToVault(file: KronoFileItem): Result<VaultItemEntity> =
    withContext(Dispatchers.IO) {
      runCatching {
        require(!file.isDirectory) { "Select a valid file to lock" }
        val src = File(file.absolutePath)
        val vaultTarget = uniqueTarget(vaultDir, "${System.currentTimeMillis()}_${file.name}.kenc")
        var originalSize = file.sizeBytes

        if (src.exists() && src.canRead() && !src.isDirectory) {
          KronoCrypto.encryptFile(src, vaultTarget)
          originalSize = src.length()
          if (src.canWrite()) {
            src.delete()
            notifyMediaScanner(src.absolutePath)
          }
        } else {
          val stream = openItemInputStream(file) ?: error("Select a valid readable file to lock")
          stream.use { input -> KronoCrypto.encryptStream(input, vaultTarget) }
          if (!file.contentUri.isNullOrBlank()) {
            runCatching { context.contentResolver.delete(Uri.parse(file.contentUri), null, null) }
          }
        }

        val entity =
          VaultItemEntity(
            fileName = file.name,
            vaultFilePath = vaultTarget.absolutePath,
            originalRelativePath = file.relativePath,
            extension = file.extension,
            sizeBytes = originalSize,
          )
        val id = database.vaultDao().insertVaultItem(entity)
        entity.copy(id = id)
      }
    }

  suspend fun unlockVaultItemToStorage(item: VaultItemEntity): Result<KronoFileItem> =
    withContext(Dispatchers.IO) {
      runCatching {
        val src = File(item.vaultFilePath)
        require(src.exists()) { "Encrypted vault file missing on storage" }
        val relParent = item.originalRelativePath.substringBeforeLast('/', "Downloads")
        val destDir = resolveRelativeDir(if (relParent == item.originalRelativePath) "Downloads" else relParent)
        val dst = uniqueTarget(destDir, item.fileName)
        if (src.extension == "kenc") {
          KronoCrypto.decryptFile(src, dst)
          src.delete()
        } else if (!src.renameTo(dst)) {
          src.copyTo(dst, overwrite = true)
          src.delete()
        }
        database.vaultDao().deleteVaultItem(item.id)
        notifyMediaScanner(dst.absolutePath)
        toFileItem(dst)
      }
    }

  suspend fun decryptVaultItemToTemp(item: VaultItemEntity): File? =
    withContext(Dispatchers.IO) {
      val src = File(item.vaultFilePath)
      if (!src.exists()) return@withContext null
      if (src.extension == "kenc") {
        runCatching {
          KronoCrypto.decryptToTempCacheFile(context, src, item.fileName)
        }.getOrNull()
      } else {
        src
      }
    }

  suspend fun deleteVaultItem(item: VaultItemEntity) =
    withContext(Dispatchers.IO) {
      File(item.vaultFilePath).delete()
      database.vaultDao().deleteVaultItem(item.id)
    }

  suspend fun findDuplicateGroups(preScannedFiles: List<KronoFileItem>? = null): List<DuplicateGroup> =
    withContext(Dispatchers.IO) {
      val allFiles =
        (preScannedFiles ?: listAllFilesRecursive()).filter { item ->
          item.sizeBytes > 0L && (File(item.absolutePath).canRead() || !item.contentUri.isNullOrBlank())
        }
      val bySize = allFiles.groupBy { it.sizeBytes }.filterValues { it.size > 1 }
      val groups = mutableListOf<DuplicateGroup>()
      for ((size, candidates) in bySize) {
        currentCoroutineContext().ensureActive()
        val byHash =
          candidates.mapNotNull { candidate ->
            currentCoroutineContext().ensureActive()
            sha256Item(candidate)?.let { hash -> hash to candidate }
          }.groupBy({ it.first }, { it.second })
        for ((hash, matches) in byHash) {
          if (matches.size > 1) {
            val sorted = matches.sortedBy { it.lastModifiedMs }
            groups.add(
              DuplicateGroup(
                hash = hash,
                fileSize = size,
                files = sorted,
                keepFilePath = sorted.first().absolutePath,
              )
            )
          }
        }
      }
      groups.sortedByDescending { it.fileSize * (it.files.size - 1) }
    }

  suspend fun findLargeFiles(
    minBytes: Long,
    preScannedFiles: List<KronoFileItem>? = null,
  ): List<KronoFileItem> =
    withContext(Dispatchers.IO) {
      (preScannedFiles ?: listAllFilesRecursive())
        .filter { it.sizeBytes >= minBytes }
        .sortedByDescending { it.sizeBytes }
    }

  suspend fun loadAllAudioTracks(preScannedFiles: List<KronoFileItem>? = null): List<AudioTrackItem> =
    withContext(Dispatchers.IO) {
      val allAudio = (preScannedFiles ?: listAllFilesRecursive()).filter { it.kind == FileKind.AUDIO }
      val presetMeta =
        mapOf(
          "Yesterday's Echo" to ("Ilayaraja" to "Golden Hits Vol.1"),
          "Chinna Chinna Aasai" to ("A.R. Rahman" to "Roja Classics"),
          "Roja Roja" to ("Ilayaraja" to "Golden Hits Vol.1"),
          "Kannukkul Nooru Nilava" to ("Ilayaraja" to "Golden Hits Vol.1"),
          "Puthu Vellai Mazhai" to ("A.R. Rahman" to "Roja Classics"),
        )
      var retriever: MediaMetadataRetriever? = null
      try {
        allAudio.map { item ->
          val cacheKey = "${item.absolutePath}|${item.lastModifiedMs}|${item.sizeBytes}"
          audioMetadataCache[cacheKey]?.let { cached -> return@map cached }

          val activeRetriever = retriever ?: MediaMetadataRetriever().also { retriever = it }
          val file = File(item.absolutePath)
          val base = item.name.substringBeforeLast('.')
          var id3Title: String? = null
          var id3Artist: String? = null
          var id3Album: String? = null
          var id3DurationMs: Long? = null

          val metaResult =
            runCatching {
              if (item.contentUri != null) {
                activeRetriever.setDataSource(context, Uri.parse(item.contentUri))
              } else {
                activeRetriever.setDataSource(file.absolutePath)
              }
              id3Title = activeRetriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)?.takeIf { it.isNotBlank() }
              id3Artist = activeRetriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)?.takeIf { it.isNotBlank() }
              id3Album = activeRetriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)?.takeIf { it.isNotBlank() }
              id3DurationMs =
                activeRetriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                  ?.toLongOrNull()
                  ?.takeIf { it > 0L }
            }
          if (metaResult.isFailure) {
            runCatching { retriever?.release() }
            retriever = null
          }

          val isSeededSandboxItem =
            !isUsingDeviceStorage && item.absolutePath.startsWith(sandboxRootDir.absolutePath)
          val fallbackMeta = if (isSeededSandboxItem) presetMeta[base] else null
          val title = id3Title ?: base
          val artist = id3Artist ?: fallbackMeta?.first ?: "Local Artist"
          val album = id3Album ?: fallbackMeta?.second ?: item.parentRelativePath.ifBlank { "Music" }
          val durationMs =
            id3DurationMs
              ?: if (file.exists() && file.canRead()) estimateWavOrAudioDurationMs(file)
              else ((item.sizeBytes / 16_000L).coerceAtLeast(15L)) * 1000L
          val peaks = extractWaveformPeaks(file, item.contentUri, 44)
          val track =
            AudioTrackItem(
              path = item.absolutePath,
              title = title,
              artist = artist,
              album = album,
              durationMs = durationMs,
              sizeBytes = item.sizeBytes,
              waveformPeaks = peaks,
              contentUri = item.contentUri,
            )
          audioMetadataCache[cacheKey] = track
          track
        }
      } finally {
        runCatching { retriever?.release() }
      }
    }

  fun searchFilesDeterministic(
    allFiles: List<KronoFileItem>,
    query: String,
    typeFilter: SearchTypeFilter,
    sizeFilter: SearchSizeFilter,
    dateFilter: SearchDateFilter,
    scopeFolderRelativePath: String?,
    specialFilter: SearchSpecialFilter = SearchSpecialFilter.NONE,
    tagsByPath: Map<String, FileTagNoteEntity> = emptyMap(),
    tagFilter: String? = null,
  ): List<KronoFileItem> {
    val q = query.trim().lowercase()
    val cleanTagFilter = tagFilter?.trim().orEmpty()
    val now = System.currentTimeMillis()
    val startOfToday = startOfTodayMs()

    val baseFiltered =
      allFiles.filter { item ->
        val tagNote = tagsByPath[item.absolutePath]
        if (cleanTagFilter.isNotEmpty()) {
          if (tagNote == null || !tagNote.tagLabel.equals(cleanTagFilter, ignoreCase = true)) {
            return@filter false
          }
        }
        if (scopeFolderRelativePath != null && scopeFolderRelativePath.isNotBlank()) {
          if (!item.relativePath.startsWith(scopeFolderRelativePath)) return@filter false
        }
        if (q.isNotEmpty()) {
          val matchesNameOrPath =
            item.name.lowercase().contains(q) || item.relativePath.lowercase().contains(q)
          val matchesTagOrNote =
            tagNote != null &&
              (tagNote.tagLabel.lowercase().contains(q) || tagNote.stickyNote.lowercase().contains(q))
          if (!matchesNameOrPath && !matchesTagOrNote) {
            return@filter false
          }
        }
        val typeMatches =
          when (typeFilter) {
            SearchTypeFilter.ALL -> true
            SearchTypeFilter.IMAGES -> item.kind == FileKind.IMAGE
            SearchTypeFilter.VIDEOS -> item.kind == FileKind.VIDEO
            SearchTypeFilter.AUDIO -> item.kind == FileKind.AUDIO
            SearchTypeFilter.PDF -> item.kind == FileKind.PDF
            SearchTypeFilter.DOCS -> item.kind == FileKind.DOCX || item.kind == FileKind.TEXT
            SearchTypeFilter.SHEETS -> item.kind == FileKind.XLSX
            SearchTypeFilter.CODE -> item.kind == FileKind.CODE
            SearchTypeFilter.APKS -> item.kind == FileKind.APK
            SearchTypeFilter.ARCHIVES -> item.kind == FileKind.ARCHIVE
          }
        if (!typeMatches) return@filter false

        val sizeMatches =
          item.sizeBytes >= sizeFilter.minBytes &&
            (sizeFilter.maxBytes == null || item.sizeBytes <= sizeFilter.maxBytes)
        if (!sizeMatches) return@filter false

        val dateMatches =
          when (dateFilter) {
            SearchDateFilter.ANY -> true
            SearchDateFilter.TODAY -> item.lastModifiedMs >= startOfToday
            SearchDateFilter.LAST_7_DAYS -> item.lastModifiedMs >= now - 7L * 24L * 3600L * 1000L
            SearchDateFilter.LAST_30_DAYS -> item.lastModifiedMs >= now - 30L * 24L * 3600L * 1000L
          }
        dateMatches
      }

    return when (specialFilter) {
      SearchSpecialFilter.NONE -> baseFiltered
      SearchSpecialFilter.ZERO_BYTE ->
        baseFiltered.filter { !it.isDirectory && it.sizeBytes == 0L }
      SearchSpecialFilter.DUPLICATE_CANDIDATES -> {
        val candidateGroups =
          baseFiltered
            .filter { !it.isDirectory && it.sizeBytes > 0L }
            .groupBy { item -> Pair(normalizeDuplicateStem(item.name), item.sizeBytes) }
            .values
            .filter { it.size >= 2 }
        candidateGroups.flatten().sortedByDescending { it.sizeBytes }
      }
    }
  }

  suspend fun extractGlanceMetadata(item: KronoFileItem): GlanceMetadata =
    withContext(Dispatchers.IO) {
      glanceMetadataCache[item.absolutePath]?.let { return@withContext it }
      val mime =
        if (item.isDirectory) "inode/directory" else guessMimeType(item.extension)
      var widthPx: Int? = null
      var heightPx: Int? = null
      var durationMs: Long? = null

      if (!item.isDirectory) {
        when (item.kind) {
          FileKind.IMAGE -> {
            runCatching {
              val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
              val f = File(item.absolutePath)
              if (f.exists() && f.canRead()) {
                BitmapFactory.decodeFile(f.absolutePath, opts)
              } else if (item.contentUri != null) {
                context.contentResolver.openInputStream(Uri.parse(item.contentUri))?.use { input ->
                  BitmapFactory.decodeStream(input, null, opts)
                }
              }
              if (opts.outWidth > 0 && opts.outHeight > 0) {
                widthPx = opts.outWidth
                heightPx = opts.outHeight
              }
            }
          }
          FileKind.VIDEO, FileKind.AUDIO -> {
            val active = runCatching { MediaMetadataRetriever() }.getOrNull()
            if (active != null) {
              try {
                runCatching {
                  val f = File(item.absolutePath)
                  if (f.exists() && f.canRead()) {
                    active.setDataSource(f.absolutePath)
                  } else if (item.contentUri != null) {
                    active.setDataSource(context, Uri.parse(item.contentUri))
                  }
                  durationMs =
                    active
                      .extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                      ?.toLongOrNull()
                      ?.takeIf { it > 0L }
                  if (item.kind == FileKind.VIDEO) {
                    widthPx =
                      active
                        .extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                        ?.toIntOrNull()
                        ?.takeIf { it > 0 }
                    heightPx =
                      active
                        .extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                        ?.toIntOrNull()
                        ?.takeIf { it > 0 }
                  }
                }
              } finally {
                runCatching { active.release() }
              }
            }
          }
          else -> Unit
        }
      }

      val meta =
        GlanceMetadata(
          filePath = item.absolutePath,
          mimeType = mime,
          widthPx = widthPx,
          heightPx = heightPx,
          durationMs = durationMs,
        )
      glanceMetadataCache[item.absolutePath] = meta
      meta
    }

  suspend fun logChronoMemory(item: KronoFileItem, actionLabel: String) =
    withContext(Dispatchers.IO) {
      runCatching {
        database.chronoMemoryDao().insertMemory(
          ChronoMemoryEntity(
            filePath = item.absolutePath,
            fileName = item.name,
            folderContext = item.parentRelativePath.ifBlank { "Storage Root" },
            actionLabel = actionLabel,
            sizeBytes = item.sizeBytes,
            kindName = item.kind.name,
          )
        )
        database.chronoMemoryDao().trimOldest()
      }
    }

  fun groupIntoChronosBuckets(files: List<KronoFileItem>): List<Pair<ChronosBucket, List<KronoFileItem>>> {
    val todayStart = startOfTodayMs()
    val dayMs = 24L * 60L * 60L * 1000L
    val yesterdayStart = todayStart - dayMs
    val weekStart = todayStart - 7L * dayMs
    val monthStart = todayStart - 30L * dayMs

    val grouped =
      files.sortedByDescending { it.lastModifiedMs }.groupBy { item ->
        when {
          item.lastModifiedMs >= todayStart -> ChronosBucket.TODAY
          item.lastModifiedMs >= yesterdayStart -> ChronosBucket.YESTERDAY
          item.lastModifiedMs >= weekStart -> ChronosBucket.THIS_WEEK
          item.lastModifiedMs >= monthStart -> ChronosBucket.THIS_MONTH
          else -> ChronosBucket.EARLIER
        }
      }
    return ChronosBucket.entries.mapNotNull { bucket ->
      grouped[bucket]?.takeIf { it.isNotEmpty() }?.let { bucket to it }
    }
  }

  suspend fun analyzeFolderSizes(
    preScannedFiles: List<KronoFileItem>? = null,
  ): Pair<Long, List<FolderSizeInfo>> =
    withContext(Dispatchers.IO) {
      if (hasMediaFallbackAccess) {
        val snapshot = (preScannedFiles ?: listAllFilesRecursive()).filter { !it.isDirectory }
        val grouped =
          snapshot.groupBy { item ->
            item.parentRelativePath.substringBefore('/').ifBlank { "Root Media" }
          }
        val total = snapshot.sumOf { it.sizeBytes.coerceAtLeast(0L) }
        val infos =
          grouped.entries.map { (folderName, files) ->
            val bytes = files.sumOf { it.sizeBytes.coerceAtLeast(0L) }
            val subCount =
              files.mapNotNull { it.parentRelativePath.substringAfter('/', "").takeIf(String::isNotBlank) }.distinct().size
            FolderSizeInfo(
              name = folderName,
              relativePath = if (folderName == "Root Media") "" else folderName,
              absolutePath = File(rootDir, folderName).absolutePath,
              totalBytes = bytes,
              directBytes = bytes,
              fileCount = files.size,
              subfolderCount = subCount,
              fractionOfRoot = if (total > 0L) (bytes.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f,
            )
          }.sortedByDescending { it.totalBytes }
        return@withContext total to infos
      }

      val activeRoot = rootDir
      val protectedCanonicals = setOf(trashDir.canonicalPath, vaultDir.canonicalPath)
      val children = activeRoot.listFiles()?.toList().orEmpty()
      val rawInfos = mutableListOf<FolderSizeInfo>()

      var rootDirectBytes = 0L
      var rootDirectCount = 0

      for (child in children) {
        currentCoroutineContext().ensureActive()
        val canonical = runCatching { child.canonicalPath }.getOrNull()
        if (canonical != null && canonical in protectedCanonicals) continue
        if (child.isDirectory) {
          var dirTotalBytes = 0L
          var dirDirectBytes = 0L
          var fileCount = 0
          var subfolderCount = 0
          val childCanonical = canonical ?: child.absolutePath
          child.walkTopDown()
            .onEnter { sub ->
              val subCanon = runCatching { sub.canonicalPath }.getOrNull()
              if (subCanon != null && subCanon in protectedCanonicals) {
                false
              } else {
                if (subCanon != childCanonical) subfolderCount++
                true
              }
            }
            .forEach { entry ->
              if (!entry.isDirectory) {
                val len = entry.length().coerceAtLeast(0L)
                dirTotalBytes += len
                fileCount++
                if (entry.parentFile?.absolutePath == child.absolutePath) {
                  dirDirectBytes += len
                }
              }
            }
          val rel = toFileItem(child, activeRoot).relativePath
          rawInfos.add(
            FolderSizeInfo(
              name = child.name,
              relativePath = rel,
              absolutePath = child.absolutePath,
              totalBytes = dirTotalBytes,
              directBytes = dirDirectBytes,
              fileCount = fileCount,
              subfolderCount = subfolderCount,
              fractionOfRoot = 0f,
            )
          )
        } else {
          rootDirectBytes += child.length().coerceAtLeast(0L)
          rootDirectCount++
        }
      }

      if (rootDirectCount > 0) {
        rawInfos.add(
          FolderSizeInfo(
            name = "Root Files",
            relativePath = "",
            absolutePath = activeRoot.absolutePath,
            totalBytes = rootDirectBytes,
            directBytes = rootDirectBytes,
            fileCount = rootDirectCount,
            subfolderCount = 0,
            fractionOfRoot = 0f,
          )
        )
      }

      val totalScanned = rawInfos.sumOf { it.totalBytes }
      val finalized =
        rawInfos
          .sortedByDescending { it.totalBytes }
          .map { info ->
            info.copy(
              fractionOfRoot =
                if (totalScanned > 0L) (info.totalBytes.toFloat() / totalScanned.toFloat()).coerceIn(0f, 1f)
                else 0f
            )
          }
      totalScanned to finalized
    }

  fun groupIntoDateSections(
    files: List<KronoFileItem>,
    nowMs: Long = System.currentTimeMillis(),
  ): List<DateFileSection> {
    if (files.isEmpty()) return emptyList()
    val sorted = files.sortedByDescending { it.lastModifiedMs }
    val grouped = sorted.groupBy { FormatUtils.startOfDayMs(it.lastModifiedMs) }
    return grouped.entries
      .sortedByDescending { it.key }
      .map { (dayStartMs, dayFiles) ->
        DateFileSection(
          label = FormatUtils.formatDateSectionLabel(dayStartMs, nowMs),
          dayStartMs = dayStartMs,
          files = dayFiles,
        )
      }
  }

  fun buildShareIntent(file: File): Intent? {
    if (!file.exists()) return null
    val uri =
      FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val mime = guessMimeType(file.extension)
    return Intent(Intent.ACTION_SEND).apply {
      type = mime
      putExtra(Intent.EXTRA_STREAM, uri)
      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
  }

  fun buildShareIntentForItem(item: KronoFileItem): Intent? {
    val f = File(item.absolutePath)
    if (f.exists() && f.canRead()) {
      return buildShareIntent(f)
    }
    val uriStr = item.contentUri ?: return null
    val uri = Uri.parse(uriStr)
    val mime = guessMimeType(item.extension)
    return Intent(Intent.ACTION_SEND).apply {
      type = mime
      putExtra(Intent.EXTRA_STREAM, uri)
      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
  }

  fun toFileItem(file: File, baseRoot: File = rootDir): KronoFileItem {
    val basePath = baseRoot.absolutePath
    val basePrefix = if (basePath.endsWith(File.separator)) basePath else "$basePath${File.separator}"
    val sandboxPath = sandboxRootDir.absolutePath
    val sandboxPrefix = if (sandboxPath.endsWith(File.separator)) sandboxPath else "$sandboxPath${File.separator}"
    val fileAbs = file.absolutePath
    val rel =
      when {
        file == baseRoot || fileAbs == basePath -> ""
        fileAbs.startsWith(basePrefix) ->
          fileAbs.removePrefix(basePrefix).replace(File.separatorChar, '/')
        fileAbs == sandboxPath -> ""
        fileAbs.startsWith(sandboxPrefix) ->
          fileAbs.removePrefix(sandboxPrefix).replace(File.separatorChar, '/')
        else -> file.name
      }
    val parentRel = rel.substringBeforeLast('/', "")
    val ext = if (file.isDirectory) "" else file.extension.lowercase()
    return KronoFileItem(
      id = file.absolutePath,
      name = file.name,
      absolutePath = file.absolutePath,
      relativePath = rel,
      parentRelativePath = parentRel,
      isDirectory = file.isDirectory,
      sizeBytes = if (file.isDirectory) 0L else file.length(),
      lastModifiedMs = file.lastModified(),
      extension = ext,
      kind = if (file.isDirectory) FileKind.FOLDER else classifyExtension(ext),
      childCount = if (file.isDirectory) (file.listFiles()?.size ?: 0) else 0,
    )
  }

  fun resolveRelativeDir(relativePath: String): File {
    val activeRoot = rootDir
    val clean = relativePath.trim('/')
    val dir = if (clean.isEmpty()) activeRoot else File(activeRoot, clean)
    val rootCanonical = activeRoot.canonicalPath
    val rootPrefix = if (rootCanonical.endsWith(File.separator)) rootCanonical else "$rootCanonical${File.separator}"
    val dirCanonical = dir.canonicalPath
    if (dirCanonical != rootCanonical && !dirCanonical.startsWith(rootPrefix)) return activeRoot
    if (!dir.exists()) dir.mkdirs()
    return dir
  }

  private fun uniqueTarget(dir: File, desiredName: String): File {
    val base = File(dir, desiredName)
    if (!base.exists()) return base
    val dotIdx = desiredName.lastIndexOf('.')
    val namePart = if (dotIdx > 0) desiredName.substring(0, dotIdx) else desiredName
    val extPart = if (dotIdx > 0) desiredName.substring(dotIdx) else ""
    var count = 1
    while (true) {
      val candidate = File(dir, "${namePart}_$count$extPart")
      if (!candidate.exists()) return candidate
      count++
    }
  }

  private fun sanitizeFileName(raw: String): String =
    raw.trim().replace(Regex("[\\\\/:*?\"<>|\\u0000-\\u001F]"), "_")

  private fun queryDisplayName(uri: Uri): String? {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
      if (cursor.moveToFirst()) {
        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        if (idx >= 0) return cursor.getString(idx)
      }
    }
    return uri.lastPathSegment?.substringAfterLast('/')
  }

  private fun sha256Item(item: KronoFileItem): String? {
    return runCatching {
      val digest = MessageDigest.getInstance("SHA-256")
      openItemInputStream(item)?.use { fis ->
        val buffer = ByteArray(16 * 1024)
        var read = fis.read(buffer)
        while (read != -1) {
          digest.update(buffer, 0, read)
          read = fis.read(buffer)
        }
      } ?: return null
      digest.digest().joinToString("") { "%02x".format(it) }
    }.getOrNull()
  }

  private fun estimateWavOrAudioDurationMs(file: File): Long {
    if (file.extension.lowercase() == "wav" && file.length() > 44) {
      runCatching {
        FileInputStream(file).use { fis ->
          val header = ByteArray(44)
          if (fis.read(header) == 44) {
            val byteRate = ByteBuffer.wrap(header, 28, 4).order(ByteOrder.LITTLE_ENDIAN).int
            if (byteRate > 0) {
              return ((file.length() - 44) * 1000L) / byteRate
            }
          }
        }
      }
    }
    return ((file.length() / 16_000L).coerceAtLeast(15L)) * 1000L
  }

  private fun extractWaveformPeaks(file: File, contentUri: String?, bars: Int): List<Float> {
    return runCatching {
      val bytes: ByteArray? =
        if (file.exists() && file.canRead() && file.length() >= 128) {
          val size = file.length().toInt().coerceAtMost(512 * 1024)
          ByteArray(size).also { buf -> FileInputStream(file).use { it.read(buf) } }
        } else if (contentUri != null) {
          context.contentResolver.openInputStream(Uri.parse(contentUri))?.use { input ->
            val maxRead = 256 * 1024
            val buf = ByteArray(maxRead)
            val n = input.read(buf)
            if (n >= 128) buf.copyOf(n) else null
          }
        } else {
          null
        }
      if (bytes == null || bytes.size < 128) return@runCatching List(bars) { 0.35f }
      val start = if (bytes.size > 64) 44 else 0
      val step = ((bytes.size - start) / bars).coerceAtLeast(1)
      (0 until bars).map { b ->
        var maxSample = 0
        val offset = start + b * step
        val end = (offset + step).coerceAtMost(bytes.size)
        for (i in offset until end step 4) {
          maxSample = maxOf(maxSample, abs(bytes[i].toInt()))
        }
        (maxSample / 128f).coerceIn(0.14f, 1.0f)
      }
    }.getOrElse { List(bars) { 0.4f } }
  }

  private fun startOfTodayMs(): Long {
    val cal = Calendar.getInstance()
    cal.set(Calendar.HOUR_OF_DAY, 0)
    cal.set(Calendar.MINUTE, 0)
    cal.set(Calendar.SECOND, 0)
    cal.set(Calendar.MILLISECOND, 0)
    return cal.timeInMillis
  }

  companion object {
    const val MAX_ARCHIVE_ENTRIES = 10_000
    const val MAX_ARCHIVE_TOTAL_BYTES = 2L * 1024L * 1024L * 1024L

    fun normalizeDuplicateStem(fileName: String): String {
      val dotIdx = fileName.lastIndexOf('.')
      var stem = if (dotIdx > 0) fileName.substring(0, dotIdx) else fileName
      stem = stem.trim().lowercase()
      val copySuffixRegex = Regex("(?:\\s*\\(\\d+\\)|[\\s_-]+copy(?:\\s*\\d*)?|[\\s_-]+dup(?:licate)?(?:\\s*\\d*)?)$")
      while (true) {
        val next = copySuffixRegex.replace(stem, "").trim()
        if (next == stem || next.isEmpty()) break
        stem = next
      }
      val ext = if (dotIdx > 0) fileName.substring(dotIdx).lowercase() else ""
      return "$stem$ext"
    }

    fun classifyExtension(ext: String): FileKind =
      when (ext.lowercase()) {
        "png", "jpg", "jpeg", "webp", "gif", "bmp", "heic", "heif" -> FileKind.IMAGE
        "mp4", "mkv", "avi", "mov", "webm", "flv", "f4v", "3gp", "3g2", "ts", "m2ts", "mts", "m4v", "wmv", "asf", "divx", "xvid", "ogv", "vob", "mpeg", "mpg", "h264", "264", "hevc", "h265", "265" -> FileKind.VIDEO
        "mp3", "wav", "aac", "flac", "ogg", "oga", "opus", "m4a", "m4b", "mka", "amr", "wma", "aiff", "weba" -> FileKind.AUDIO
        "pdf" -> FileKind.PDF
        "docx", "doc" -> FileKind.DOCX
        "xlsx", "xls", "csv" -> FileKind.XLSX
        "html", "htm", "css", "js", "json", "xml", "kt", "py", "yaml", "yml", "toml", "sh", "java", "sql", "c", "cpp", "h", "tsx", "jsx", "gradle", "kts", "properties", "svg" -> FileKind.CODE
        "txt", "md", "log", "ini", "conf", "cfg", "env", "gitignore", "tsv" -> FileKind.TEXT
        "apk" -> FileKind.APK
        "zip", "rar", "7z", "tar", "gz" -> FileKind.ARCHIVE
        else -> FileKind.OTHER
      }

    fun guessMimeType(ext: String): String {
      val cleanExt = ext.lowercase().trimStart('.')
      if (cleanExt.isEmpty()) return "application/octet-stream"
      return when (cleanExt) {
        "png" -> "image/png"
        "jpg", "jpeg" -> "image/jpeg"
        "webp" -> "image/webp"
        "gif" -> "image/gif"
        "bmp" -> "image/bmp"
        "svg" -> "image/svg+xml"
        "heic", "heif" -> "image/heic"
        "mp4", "m4v" -> "video/mp4"
        "mkv" -> "video/x-matroska"
        "webm" -> "video/webm"
        "avi", "divx", "xvid" -> "video/x-msvideo"
        "mov" -> "video/quicktime"
        "3gp", "3g2" -> "video/3gpp"
        "flv", "f4v" -> "video/x-flv"
        "ts", "m2ts", "mts" -> "video/mp2t"
        "wmv" -> "video/x-ms-wmv"
        "asf" -> "video/x-ms-asf"
        "ogv" -> "video/ogg"
        "mpeg", "mpg", "vob" -> "video/mpeg"
        "h264", "264" -> "video/avc"
        "hevc", "h265", "265" -> "video/hevc"
        "mp3" -> "audio/mpeg"
        "aac" -> "audio/aac"
        "m4a", "m4b" -> "audio/mp4"
        "wav" -> "audio/wav"
        "flac" -> "audio/flac"
        "ogg", "oga" -> "audio/ogg"
        "opus" -> "audio/opus"
        "mka" -> "audio/x-matroska"
        "amr" -> "audio/amr"
        "wma" -> "audio/x-ms-wma"
        "aiff" -> "audio/aiff"
        "weba" -> "audio/webm"
        "pdf" -> "application/pdf"
        "doc" -> "application/msword"
        "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
        "xls" -> "application/vnd.ms-excel"
        "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        "ppt" -> "application/vnd.ms-powerpoint"
        "pptx" -> "application/vnd.openxmlformats-officedocument.presentationml.presentation"
        "odt" -> "application/vnd.oasis.opendocument.text"
        "ods" -> "application/vnd.oasis.opendocument.spreadsheet"
        "odp" -> "application/vnd.oasis.opendocument.presentation"
        "rtf" -> "application/rtf"
        "epub" -> "application/epub+zip"
        "txt", "log", "ini", "conf", "cfg", "env", "gitignore",
        "kt", "py", "java", "c", "cpp", "h", "sh", "yaml", "yml",
        "toml", "sql", "properties", "gradle", "kts" -> "text/plain"
        "md" -> "text/markdown"
        "csv" -> "text/csv"
        "tsv" -> "text/tab-separated-values"
        "html", "htm" -> "text/html"
        "css" -> "text/css"
        "js", "jsx", "tsx" -> "application/javascript"
        "json" -> "application/json"
        "xml" -> "application/xml"
        "zip" -> "application/zip"
        "rar" -> "application/vnd.rar"
        "7z" -> "application/x-7z-compressed"
        "tar" -> "application/x-tar"
        "gz" -> "application/gzip"
        "apk" -> "application/vnd.android.package-archive"
        else ->
          android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(cleanExt)
            ?: "application/octet-stream"
      }
    }
  }
}
