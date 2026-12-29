package com.linkload.downloader.service

import android.Manifest
import android.app.Notification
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
import com.example.R
import com.linkload.downloader.MainActivity
import com.linkload.downloader.receiver.DownloadActionReceiver
import com.linkload.downloader.util.FormatUtils

object NotificationHelper {
    const val CHANNEL_ACTIVE = "linkload_active_downloads"
    const val CHANNEL_COMPLETED = "linkload_completed_downloads"
    const val FOREGROUND_NOTIFICATION_ID = 1001

    fun createChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(NotificationManager::class.java) ?: return
            val active = NotificationChannel(
                CHANNEL_ACTIVE,
                context.getString(R.string.notification_channel_downloads),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = context.getString(R.string.notification_channel_downloads_desc)
                setShowBadge(false)
            }
            val completed = NotificationChannel(
                CHANNEL_COMPLETED,
                context.getString(R.string.notification_channel_completed),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = context.getString(R.string.notification_channel_completed_desc)
            }
            nm.createNotificationChannel(active)
            nm.createNotificationChannel(completed)
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun buildProgressNotification(
        context: Context,
        downloadId: Long,
        title: String,
        downloadedBytes: Long,
        totalBytes: Long,
        speedBytesPerSec: Long,
        activeCount: Int,
    ): Notification {
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_OPEN_TAB, "queue")
        }
        val contentPi = PendingIntent.getActivity(
            context,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val pauseIntent = Intent(context, DownloadActionReceiver::class.java).apply {
            action = DownloadActionReceiver.ACTION_PAUSE
            putExtra(DownloadActionReceiver.EXTRA_DOWNLOAD_ID, downloadId)
        }
        val pausePi = PendingIntent.getBroadcast(
            context,
            (downloadId * 10 + 1).toInt(),
            pauseIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val cancelIntent = Intent(context, DownloadActionReceiver::class.java).apply {
            action = DownloadActionReceiver.ACTION_CANCEL
            putExtra(DownloadActionReceiver.EXTRA_DOWNLOAD_ID, downloadId)
        }
        val cancelPi = PendingIntent.getBroadcast(
            context,
            (downloadId * 10 + 2).toInt(),
            cancelIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val indeterminate = totalBytes <= 0L
        val progress = if (!indeterminate) {
            ((downloadedBytes.toDouble() / totalBytes.toDouble()) * 100.0).toInt().coerceIn(0, 100)
        } else {
            0
        }
        val subtitle = buildString {
            append(FormatUtils.formatBytes(downloadedBytes))
            if (!indeterminate) {
                append(" / ")
                append(FormatUtils.formatBytes(totalBytes))
            }
            if (speedBytesPerSec > 0L) {
                append(" • ")
                append(FormatUtils.formatSpeed(speedBytesPerSec))
            }
            if (activeCount > 1) {
                append(" (+${activeCount - 1} more)")
            }
        }

        return NotificationCompat.Builder(context, CHANNEL_ACTIVE)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setProgress(100, progress, indeterminate)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(contentPi)
            .addAction(0, context.getString(R.string.action_pause), pausePi)
            .addAction(0, context.getString(R.string.action_cancel), cancelPi)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    fun showCompletedNotification(
        context: Context,
        downloadId: Long,
        fileName: String,
        sizeBytes: Long,
        success: Boolean,
        errorMessage: String? = null,
    ) {
        if (!hasNotificationPermission(context)) return
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_OPEN_TAB, "downloads")
        }
        val contentPi = PendingIntent.getActivity(
            context,
            downloadId.toInt(),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_COMPLETED)
            .setSmallIcon(
                if (success) android.R.drawable.stat_sys_download_done else android.R.drawable.stat_notify_error,
            )
            .setContentTitle(if (success) "Download complete" else "Download failed")
            .setContentText(
                if (success) "$fileName • ${FormatUtils.formatBytes(sizeBytes)}"
                else "$fileName: ${errorMessage ?: "Transfer failed"}",
            )
            .setAutoCancel(true)
            .setContentIntent(contentPi)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()

        try {
            NotificationManagerCompat.from(context).notify((2000L + downloadId).toInt(), notification)
        } catch (_: SecurityException) {
            // Permission revoked concurrently
        }
    }
}
