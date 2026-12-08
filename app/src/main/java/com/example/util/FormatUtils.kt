package com.example.util

import androidx.compose.material.icons.Icons
import com.example.ui.icons.rounded.Android
import com.example.ui.icons.rounded.AudioFile
import com.example.ui.icons.rounded.Code
import com.example.ui.icons.rounded.Description
import com.example.ui.icons.rounded.Folder
import com.example.ui.icons.rounded.FolderZip
import com.example.ui.icons.rounded.Image
import com.example.ui.icons.rounded.InsertDriveFile
import com.example.ui.icons.rounded.PictureAsPdf
import com.example.ui.icons.rounded.TableChart
import com.example.ui.icons.rounded.VideoFile
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.model.FileKind
import com.example.ui.theme.DefaultTextSecondary
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonGreen
import com.example.ui.theme.NeonRed
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.WarmAmber
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object FormatUtils {
  fun formatBytes(bytes: Long): String {
    if (bytes < 1024L) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
    val mb = kb / 1024.0
    if (mb < 1024.0) return String.format(Locale.US, "%.1f MB", mb)
    val gb = mb / 1024.0
    return String.format(Locale.US, "%.1f GB", gb)
  }

  fun formatGbShort(bytes: Long): String {
    val gb = bytes / (1024.0 * 1024.0 * 1024.0)
    return if (gb >= 10.0) String.format(Locale.US, "%.0f GB", gb)
    else String.format(Locale.US, "%.1f GB", gb)
  }

  fun formatDuration(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val hours = totalSec / 3600L
    val mins = (totalSec % 3600L) / 60L
    val secs = totalSec % 60L
    return if (hours > 0L) {
      String.format(Locale.US, "%d:%02d:%02d", hours, mins, secs)
    } else {
      String.format(Locale.US, "%02d:%02d", mins, secs)
    }
  }

  fun formatRelativeTime(timestampMs: Long): String {
    val diff = System.currentTimeMillis() - timestampMs
    if (diff < 60_000L) return "Just now"
    val mins = diff / 60_000L
    if (mins < 60L) return "${mins}m ago"
    val hours = mins / 60L
    if (hours < 24L) return "${hours}h ago"
    val days = hours / 24L
    if (days < 7L) return "${days}d ago"
    return SimpleDateFormat("MMM dd, yyyy", Locale.US).format(Date(timestampMs))
  }

  fun formatDateShort(timestampMs: Long): String =
    SimpleDateFormat("MMM dd • HH:mm", Locale.US).format(Date(timestampMs))

  fun startOfDayMs(timestampMs: Long): Long {
    val cal = Calendar.getInstance()
    cal.timeInMillis = timestampMs.coerceAtLeast(0L)
    cal.set(Calendar.HOUR_OF_DAY, 0)
    cal.set(Calendar.MINUTE, 0)
    cal.set(Calendar.SECOND, 0)
    cal.set(Calendar.MILLISECOND, 0)
    return cal.timeInMillis
  }

  fun formatDateSectionLabel(timestampMs: Long, nowMs: Long = System.currentTimeMillis()): String {
    val safeTs = timestampMs.coerceAtLeast(0L)
    val targetDay = startOfDayMs(safeTs)
    val today = startOfDayMs(nowMs)
    val cal = Calendar.getInstance()
    cal.timeInMillis = today
    cal.add(Calendar.DAY_OF_YEAR, -1)
    val yesterday = cal.timeInMillis
    return when (targetDay) {
      today -> "Today"
      yesterday -> "Yesterday"
      else -> SimpleDateFormat("MMM d, yyyy", Locale.US).format(Date(safeTs))
    }
  }

  fun iconForKind(kind: FileKind): ImageVector =
    when (kind) {
      FileKind.FOLDER -> Icons.Rounded.Folder
      FileKind.IMAGE -> Icons.Rounded.Image
      FileKind.VIDEO -> Icons.Rounded.VideoFile
      FileKind.AUDIO -> Icons.Rounded.AudioFile
      FileKind.PDF -> Icons.Rounded.PictureAsPdf
      FileKind.DOCX -> Icons.Rounded.Description
      FileKind.XLSX -> Icons.Rounded.TableChart
      FileKind.CODE -> Icons.Rounded.Code
      FileKind.TEXT -> Icons.Rounded.Description
      FileKind.APK -> Icons.Rounded.Android
      FileKind.ARCHIVE -> Icons.Rounded.FolderZip
      FileKind.OTHER -> Icons.Rounded.InsertDriveFile
    }

  fun accentForKind(kind: FileKind): Color =
    when (kind) {
      FileKind.FOLDER -> NeonCyan
      FileKind.IMAGE -> NeonCyan
      FileKind.VIDEO -> NeonViolet
      FileKind.AUDIO -> WarmAmber
      FileKind.PDF -> NeonRed
      FileKind.DOCX -> NeonCyan
      FileKind.XLSX -> NeonGreen
      FileKind.CODE -> NeonViolet
      FileKind.TEXT -> DefaultTextSecondary
      FileKind.APK -> NeonGreen
      FileKind.ARCHIVE -> WarmAmber
      FileKind.OTHER -> DefaultTextSecondary
    }
}
