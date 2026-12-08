package com.example.util

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

object KronoNotificationHelper {
  const val CHANNEL_ALERTS = "krono_heads_up_alerts"
  const val CHANNEL_MEDIA = "krono_media_playback"

  const val EXTRA_TARGET_ROUTE = "krono_target_route"
  const val EXTRA_VIDEO_PATH = "krono_video_path"
  const val EXTRA_VIDEO_POSITION_MS = "krono_video_position_ms"
  const val ROUTE_NOTIFICATIONS = "notifications"
  const val ROUTE_CLEANUP_DUPLICATES = "cleanup_duplicates"
  const val ROUTE_CLEANUP_LARGE = "cleanup_large"
  const val ROUTE_VIDEO_PLAYER = "video_player"
  const val NOTIFICATION_ID_VIDEO_BG = 1099

  fun ensureChannels(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
      val alertsChannel =
        NotificationChannel(
            CHANNEL_ALERTS,
            "Storage & Playback Alerts",
            NotificationManager.IMPORTANCE_HIGH,
          )
          .apply {
            description = "Heads-up alerts for low storage, duplicate files, and 30-min playback inactivity"
            enableVibration(true)
          }
      val mediaChannel =
        NotificationChannel(
            CHANNEL_MEDIA,
            "Audio Playback",
            NotificationManager.IMPORTANCE_LOW,
          )
          .apply {
            description = "Background Vinyl & Video Audio Player controls"
          }
      manager.createNotificationChannel(alertsChannel)
      manager.createNotificationChannel(mediaChannel)
    }
  }

  fun hasNotificationPermission(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED
    } else {
      true
    }
  }

  fun postVideoBackgroundNotification(
    context: Context,
    title: String,
    videoPath: String,
    positionMs: Long,
  ) {
    ensureChannels(context)
    if (!hasNotificationPermission(context)) return

    val launchIntent =
      Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        putExtra(EXTRA_TARGET_ROUTE, ROUTE_VIDEO_PLAYER)
        putExtra(EXTRA_VIDEO_PATH, videoPath)
        putExtra(EXTRA_VIDEO_POSITION_MS, positionMs.coerceAtLeast(0L))
      }
    val pendingIntent =
      PendingIntent.getActivity(
        context,
        NOTIFICATION_ID_VIDEO_BG,
        launchIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

    val notification =
      NotificationCompat.Builder(context, CHANNEL_MEDIA)
        .setSmallIcon(R.drawable.ic_notification_krono)
        .setContentTitle(title.ifBlank { "Video Audio" })
        .setContentText("Playing video audio in background • Tap to return")
        .setPriority(NotificationCompat.PRIORITY_LOW)
        .setCategory(NotificationCompat.CATEGORY_TRANSPORT)
        .setOngoing(true)
        .setOnlyAlertOnce(true)
        .setContentIntent(pendingIntent)
        .build()

    runCatching {
      if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
          ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
      ) {
        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID_VIDEO_BG, notification)
      }
    }
  }

  fun cancelVideoBackgroundNotification(context: Context) {
    runCatching {
      NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID_VIDEO_BG)
    }
  }

  fun postHeadsUpAlert(
    context: Context,
    notificationId: Int,
    title: String,
    message: String,
    targetRoute: String = ROUTE_NOTIFICATIONS,
  ) {
    ensureChannels(context)
    if (!hasNotificationPermission(context)) return

    val launchIntent =
      Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        putExtra(EXTRA_TARGET_ROUTE, targetRoute)
      }
    val pendingIntent =
      PendingIntent.getActivity(
        context,
        notificationId,
        launchIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

    val actionLabel =
      if (targetRoute.startsWith("cleanup")) "Open Cleanup" else "View Alerts"
    val actionIntent =
      PendingIntent.getActivity(
        context,
        notificationId + 10_000,
        launchIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

    val notification =
      NotificationCompat.Builder(context, CHANNEL_ALERTS)
        .setSmallIcon(R.drawable.ic_notification_krono)
        .setContentTitle(title)
        .setContentText(message)
        .setStyle(NotificationCompat.BigTextStyle().bigText(message))
        .setPriority(NotificationCompat.PRIORITY_HIGH)
        .setCategory(NotificationCompat.CATEGORY_STATUS)
        .setAutoCancel(true)
        .setContentIntent(pendingIntent)
        .addAction(R.drawable.ic_notification_krono, actionLabel, actionIntent)
        .build()

    runCatching {
      if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
          ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
      ) {
        NotificationManagerCompat.from(context).notify(notificationId, notification)
      }
    }
  }
}
