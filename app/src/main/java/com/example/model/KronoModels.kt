package com.example.model

enum class FileCategory(val label: String) {
  PHOTOS("Photos"),
  VIDEOS("Videos"),
  AUDIO("Audio / MP3"),
  DOCUMENTS("Documents"),
  DOWNLOADS("Downloads"),
  APKS("APKs"),
  ARCHIVES("ZIP / RAR"),
}

enum class FileKind {
  FOLDER,
  IMAGE,
  VIDEO,
  AUDIO,
  PDF,
  DOCX,
  XLSX,
  CODE,
  TEXT,
  APK,
  ARCHIVE,
  OTHER,
}

data class KronoFileItem(
  val id: String,
  val name: String,
  val absolutePath: String,
  val relativePath: String,
  val parentRelativePath: String,
  val isDirectory: Boolean,
  val sizeBytes: Long,
  val lastModifiedMs: Long,
  val extension: String,
  val kind: FileKind,
  val childCount: Int = 0,
  val contentUri: String? = null,
)

enum class SortBy(val label: String) {
  NAME("Name"),
  SIZE("Size"),
  DATE("Date"),
  TYPE("Type"),
}

enum class FilesViewMode {
  FOLDER,
  CHRONOS,
}

enum class ChronosBucket(val label: String) {
  TODAY("Today"),
  YESTERDAY("Yesterday"),
  THIS_WEEK("This Week"),
  THIS_MONTH("This Month"),
  EARLIER("Earlier"),
}

data class DateFileSection(
  val label: String,
  val dayStartMs: Long,
  val files: List<KronoFileItem>,
)

data class StorageStats(
  val totalBytes: Long = 128L * 1024 * 1024 * 1024,
  val usedBytes: Long = 64L * 1024 * 1024 * 1024,
  val freeBytes: Long = 64L * 1024 * 1024 * 1024,
  val kronoManagedBytes: Long = 0L,
  val categorySummaries: Map<FileCategory, CategorySummary> = emptyMap(),
) {
  val usedFraction: Float
    get() = if (totalBytes > 0) (usedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
}

data class CategorySummary(
  val category: FileCategory,
  val itemCount: Int,
  val totalBytes: Long,
)

data class DuplicateGroup(
  val hash: String,
  val fileSize: Long,
  val files: List<KronoFileItem>,
  val keepFilePath: String,
)

enum class SearchTypeFilter(val label: String) {
  ALL("All"),
  IMAGES("Images"),
  VIDEOS("Videos"),
  AUDIO("Audio"),
  PDF("PDF"),
  DOCS("Docs"),
  SHEETS("Sheets"),
  CODE("Code"),
  APKS("APKs"),
  ARCHIVES("ZIP/RAR"),
}

enum class SearchSizeFilter(val label: String, val minBytes: Long, val maxBytes: Long?) {
  ANY("Any Size", 0L, null),
  SMALL("< 1 MB", 0L, 1024L * 1024L),
  OVER_1MB("> 1 MB", 1024L * 1024L, null),
  OVER_100MB("> 100 MB", 100L * 1024L * 1024L, null),
  OVER_500MB("> 500 MB", 500L * 1024L * 1024L, null),
}

enum class SearchDateFilter(val label: String) {
  ANY("Any Time"),
  TODAY("Today"),
  LAST_7_DAYS("Last 7 Days"),
  LAST_30_DAYS("Last 30 Days"),
}

enum class SearchScope(val label: String) {
  ENTIRE_STORAGE("Entire Storage"),
  CURRENT_FOLDER("Current Folder"),
}

enum class CleanupSizeFilter(val label: String, val minBytes: Long) {
  ALL("All Large", 100L * 1024L),
  OVER_1MB("> 1 MB", 1024L * 1024L),
  OVER_10MB("> 10 MB", 10L * 1024L * 1024L),
  OVER_100MB("> 100 MB", 100L * 1024L * 1024L),
  OVER_500MB("> 500 MB", 500L * 1024L * 1024L),
  OVER_1GB("> 1 GB", 1024L * 1024L * 1024L),
}

data class AudioTrackItem(
  val path: String,
  val title: String,
  val artist: String,
  val album: String,
  val durationMs: Long,
  val sizeBytes: Long,
  val waveformPeaks: List<Float>,
  val contentUri: String? = null,
)

enum class BiometricVisualState {
  IDLE_SCANNING,
  SUCCESS,
  FAILURE,
}

enum class NotificationCategory {
  STORAGE_DUPLICATES,
  ACTIVITY,
}

enum class NotificationSeverity {
  WARNING,
  CYAN_INFO,
  VIOLET_SYSTEM,
}

enum class RepeatModeState {
  OFF,
  ALL,
  ONE,
}

enum class ChronoMoodPhase(val label: String) {
  MORNING("Morning"),
  AFTERNOON("Afternoon"),
  EVENING("Evening"),
  NIGHT("Night"),
}

enum class ChronoMoodMode(val key: String, val label: String, val subtitle: String) {
  AUTO("AUTO", "Auto", "Follows time of day smoothly"),
  MORNING("MORNING", "Morning", "Soft sunrise warm clay"),
  AFTERNOON("AFTERNOON", "Afternoon", "Crisp sky & emerald daylight"),
  EVENING("EVENING", "Evening", "Golden amber & twilight slate"),
  NIGHT("NIGHT", "Night", "Cool indigo & aurora cyan");

  fun resolvePhase(hourOfDay: Int): ChronoMoodPhase =
    when (this) {
      AUTO ->
        when (hourOfDay) {
          in 5..11 -> ChronoMoodPhase.MORNING
          in 12..16 -> ChronoMoodPhase.AFTERNOON
          in 17..20 -> ChronoMoodPhase.EVENING
          else -> ChronoMoodPhase.NIGHT
        }
      MORNING -> ChronoMoodPhase.MORNING
      AFTERNOON -> ChronoMoodPhase.AFTERNOON
      EVENING -> ChronoMoodPhase.EVENING
      NIGHT -> ChronoMoodPhase.NIGHT
    }

  companion object {
    fun fromKey(key: String?): ChronoMoodMode =
      entries.firstOrNull { it.key == key } ?: AUTO
  }
}

enum class ChronoContextFocus(val label: String) {
  GENERAL("General"),
  MEDIA("Media"),
  DOCS("Docs"),
  VAULT("Vault"),
  CLEANUP("Cleanup"),
  CALENDAR("Calendar"),
}

enum class IntentActionType(val label: String) {
  RENAME("Rename"),
  MOVE("Move"),
  ZIP("Create ZIP"),
  SHARE("Share"),
  VAULT("Move to Vault"),
  DELETE("Move to Trash"),
}

enum class CalendarDisplayMode(val label: String) {
  MONTH("Month"),
  WEEK("Week"),
}

enum class SearchSpecialFilter(val label: String) {
  NONE("All Matches"),
  ZERO_BYTE("0-Byte Empty"),
  DUPLICATE_CANDIDATES("Duplicate Candidates"),
}

data class GlanceMetadata(
  val filePath: String,
  val mimeType: String,
  val widthPx: Int? = null,
  val heightPx: Int? = null,
  val durationMs: Long? = null,
)

enum class TagPreset(val label: String, val colorHex: Long) {
  WORK("#Work", 0xFF0369A1),
  INVOICE("#Invoice", 0xFFB45309),
  EXAM("#Exam", 0xFF7C3AED),
  PERSONAL("#Personal", 0xFF059669),
  IMPORTANT("#Important", 0xFFDC2626),
  ;

  companion object {
    fun colorForTag(tagLabel: String): Long =
      entries.firstOrNull { it.label.equals(tagLabel.trim(), ignoreCase = true) }?.colorHex
        ?: 0xFF0284C7
  }
}

enum class VaultAutoLockDelay(val key: String, val label: String, val delayMs: Long) {
  IMMEDIATE("IMMEDIATE", "Immediate", 0L),
  SECONDS_30("SECONDS_30", "30 sec", 30_000L),
  MINUTE_1("MINUTE_1", "1 min", 60_000L),
  MINUTES_5("MINUTES_5", "5 min", 300_000L),
  ;

  companion object {
    fun fromKey(key: String?): VaultAutoLockDelay =
      entries.firstOrNull { it.key == key } ?: IMMEDIATE
  }
}

enum class ImageCompressPreset(
  val label: String,
  val jpegQuality: Int,
  val maxDimPx: Int,
) {
  BALANCED("Balanced (85% • 1920px)", 85, 1920),
  COMPACT("Compact (72% • 1280px)", 72, 1280),
  TINY("Lightest (55% • 800px)", 55, 800),
}

data class AbLoopState(
  val pointAMs: Long? = null,
  val pointBMs: Long? = null,
  val enabled: Boolean = false,
) {
  val isConfigured: Boolean
    get() = pointAMs != null && pointBMs != null && pointBMs > pointAMs
}

data class BackgroundVideoSource(
  val videoPath: String,
  val title: String,
)

data class FolderSizeInfo(
  val name: String,
  val relativePath: String,
  val absolutePath: String,
  val totalBytes: Long,
  val directBytes: Long,
  val fileCount: Int,
  val subfolderCount: Int,
  val fractionOfRoot: Float,
)

data class FolderAnalyzerUiState(
  val isScanning: Boolean = false,
  val rootLabel: String = "",
  val totalScannedBytes: Long = 0L,
  val folders: List<FolderSizeInfo> = emptyList(),
  val lastScannedAtMs: Long = 0L,
)

data class WifiSharedItem(
  val id: String,
  val name: String,
  val absolutePath: String,
  val relativePath: String,
  val sizeBytes: Long,
  val extension: String,
  val contentUri: String? = null,
)

data class WifiTransferEvent(
  val id: Long,
  val direction: String,
  val fileName: String,
  val sizeBytes: Long,
  val timestampMs: Long = System.currentTimeMillis(),
)

data class WifiTransferUiState(
  val isRunning: Boolean = false,
  val serverUrl: String = "",
  val hostIp: String = "",
  val port: Int = 0,
  val sharedItems: List<WifiSharedItem> = emptyList(),
  val events: List<WifiTransferEvent> = emptyList(),
  val uploadsFolderRel: String = "Uploads",
  val lastError: String? = null,
)


