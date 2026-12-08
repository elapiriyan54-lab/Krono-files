package com.example.util

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.os.Build
import com.example.data.local.KronoDatabase
import com.example.data.local.KronoPreferences
import com.example.data.local.NotificationEntity
import com.example.data.storage.KronoStorageRepository
import com.example.model.NotificationCategory
import com.example.model.NotificationSeverity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Play-policy compliant periodic JobService that monitors device storage space
 * in the background when enabled by the user, even if KronoFiles was swiped closed.
 * Subject to OS Doze/App Standby batching without exact alarms or wake locks.
 */
class KronoStorageMonitorJobService : JobService() {
  private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  @Volatile private var activeJob: Job? = null

  override fun onStartJob(params: JobParameters?): Boolean {
    activeJob?.cancel()
    activeJob =
      serviceScope.launch {
        var needsReschedule = false
        try {
          val prefs = KronoPreferences(applicationContext)
          val notifPrefs = prefs.notificationPrefs.first()
          if (!notifPrefs.backgroundMonitorEnabled || !notifPrefs.lowStorageEnabled) {
            return@launch
          }
          val now = System.currentTimeMillis()
          val lastAlertMs = prefs.lastBgLowStorageAlertMs.first()
          // Prevent notification spam: at most once every 24 hours in background
          if (now - lastAlertMs < COOLDOWN_MS) return@launch

          val db = KronoDatabase.getInstance(applicationContext)
          val repo = KronoStorageRepository(applicationContext, db)
          val stats = repo.computeStorageStats(preScannedFiles = emptyList())
          val freeFraction =
            if (stats.totalBytes > 0L) stats.freeBytes.toFloat() / stats.totalBytes.toFloat()
            else 1f

          if (freeFraction < 0.15f) {
            prefs.setLastBgLowStorageAlertMs(now)
            val msg =
              "Only ${FormatUtils.formatGbShort(stats.freeBytes)} (${(freeFraction * 100).toInt()}%) free space left on device storage."
            db.notificationDao().insertNotificationAndTrim(
              NotificationEntity(
                title = "Low Storage Warning",
                message = msg,
                category = NotificationCategory.STORAGE_DUPLICATES,
                severity = NotificationSeverity.WARNING,
                actionLabel = "Smart Cleanup",
                actionRoute = KronoNotificationHelper.ROUTE_CLEANUP_LARGE,
              )
            )
            if (notifPrefs.headsUpPushEnabled) {
              KronoNotificationHelper.postHeadsUpAlert(
                context = applicationContext,
                notificationId = 1001,
                title = "KronoFiles: Low Storage Warning",
                message = msg,
                targetRoute = KronoNotificationHelper.ROUTE_CLEANUP_LARGE,
              )
            }
          }
        } catch (_: CancellationException) {
          needsReschedule = true
        } catch (_: Throwable) {
          needsReschedule = false
        } finally {
          jobFinished(params, needsReschedule)
        }
      }
    return true
  }

  override fun onStopJob(params: JobParameters?): Boolean {
    activeJob?.cancel()
    activeJob = null
    return true
  }

  override fun onDestroy() {
    activeJob?.cancel()
    serviceScope.cancel()
    super.onDestroy()
  }

  companion object {
    private const val JOB_ID = 4101
    private const val INTERVAL_MS = 6L * 60L * 60L * 1000L // Every 6 hours
    private const val COOLDOWN_MS = 24L * 60L * 60L * 1000L // Max 1 push per 24h

    fun syncSchedule(context: Context, enabled: Boolean) {
      val scheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler ?: return
      if (!enabled) {
        scheduler.cancel(JOB_ID)
        return
      }
      if (scheduler.allPendingJobs.any { it.id == JOB_ID }) return
      val component = ComponentName(context, KronoStorageMonitorJobService::class.java)
      val jobBuilder =
        JobInfo.Builder(JOB_ID, component)
          .setPeriodic(INTERVAL_MS)
          .setPersisted(false)
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        jobBuilder.setRequiresBatteryNotLow(true)
      }
      val job = jobBuilder.build()
      runCatching { scheduler.schedule(job) }
    }
  }
}
