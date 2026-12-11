package com.example.download

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.ForegroundInfo
import androidx.work.WorkManager
import com.example.MainActivity
import com.example.R
import com.example.util.FormatUtils
import java.util.UUID

class DownloadNotificationHelper(private val context: Context) {

  companion object {
    const val CHANNEL_PROGRESS = "download_progress_channel"
    const val CHANNEL_COMPLETE = "download_complete_channel"
  }

  init {
    ensureChannels()
  }

  fun ensureChannels() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
      val progressChannel =
        NotificationChannel(
            CHANNEL_PROGRESS,
            context.getString(R.string.notification_channel_progress),
            NotificationManager.IMPORTANCE_LOW,
          )
          .apply { description = "Live download progress and speed notifications" }
      val completeChannel =
        NotificationChannel(
            CHANNEL_COMPLETE,
            context.getString(R.string.notification_channel_complete),
            NotificationManager.IMPORTANCE_DEFAULT,
          )
          .apply { description = "Alerts when video downloads finish or fail" }
      manager.createNotificationChannel(progressChannel)
      manager.createNotificationChannel(completeChannel)
    }
  }

  fun createForegroundInfo(
    downloadId: String,
    workerId: UUID,
    title: String,
    progress: Int,
    speedBytesPerSec: Long,
    etaSeconds: Long,
    indeterminate: Boolean = false,
  ): ForegroundInfo {
    val notification =
      buildProgressNotification(downloadId, workerId, title, progress, speedBytesPerSec, etaSeconds, indeterminate)
    val notifId = notificationIdFor(downloadId)
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      ForegroundInfo(notifId, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
    } else {
      ForegroundInfo(notifId, notification)
    }
  }

  fun buildProgressNotification(
    downloadId: String,
    workerId: UUID,
    title: String,
    progress: Int,
    speedBytesPerSec: Long,
    etaSeconds: Long,
    indeterminate: Boolean,
  ): Notification {
    val cancelIntent = WorkManager.getInstance(context).createCancelPendingIntent(workerId)
    val openIntent = createLaunchPendingIntent("progress")
    val subText =
      if (indeterminate) {
        "Connecting..."
      } else {
        "${progress}% • ${FormatUtils.formatSpeed(speedBytesPerSec)} • ${FormatUtils.formatEta(etaSeconds)}"
      }

    return NotificationCompat.Builder(context, CHANNEL_PROGRESS)
      .setSmallIcon(android.R.drawable.stat_sys_download)
      .setContentTitle(title)
      .setContentText(subText)
      .setOnlyAlertOnce(true)
      .setOngoing(true)
      .setProgress(100, progress.coerceIn(0, 100), indeterminate)
      .setContentIntent(openIntent)
      .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Cancel", cancelIntent)
      .build()
  }

  fun showCompletionNotification(downloadId: String, title: String, fileSize: Long) {
    if (!hasNotificationPermission()) return
    val openIntent = createLaunchPendingIntent("finished")
    val notification =
      NotificationCompat.Builder(context, CHANNEL_COMPLETE)
        .setSmallIcon(android.R.drawable.stat_sys_download_done)
        .setContentTitle("Download Complete")
        .setContentText("$title (${FormatUtils.formatBytes(fileSize)})")
        .setAutoCancel(true)
        .setContentIntent(openIntent)
        .build()
    NotificationManagerCompat.from(context).notify(notificationIdFor(downloadId) + 10000, notification)
  }

  fun showFailureNotification(downloadId: String, title: String, messageEn: String) {
    if (!hasNotificationPermission()) return
    val openIntent = createLaunchPendingIntent("progress")
    val notification =
      NotificationCompat.Builder(context, CHANNEL_COMPLETE)
        .setSmallIcon(android.R.drawable.stat_notify_error)
        .setContentTitle("Download Failed: $title")
        .setContentText(messageEn)
        .setAutoCancel(true)
        .setContentIntent(openIntent)
        .build()
    NotificationManagerCompat.from(context).notify(notificationIdFor(downloadId) + 20000, notification)
  }

  fun cancelProgressNotification(downloadId: String) {
    NotificationManagerCompat.from(context).cancel(notificationIdFor(downloadId))
  }

  private fun hasNotificationPermission(): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED
    } else {
      true
    }
  }

  private fun createLaunchPendingIntent(targetTab: String): PendingIntent {
    val intent =
      Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        putExtra("target_tab", targetTab)
      }
    return PendingIntent.getActivity(
      context,
      targetTab.hashCode(),
      intent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
  }

  private fun notificationIdFor(downloadId: String): Int {
    return (downloadId.hashCode() and 0x7FFFFFFF) % 9000 + 1000
  }
}
