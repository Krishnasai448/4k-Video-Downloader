package com.linkload.downloader.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.linkload.downloader.LinkLoadApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Foreground service (dataSync) keeping active authorized media downloads alive
 * with live progress notifications and compliant Android 14+ foregroundServiceType.
 */
class LinkLoadDownloadService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onCreate() {
        super.onCreate()
        NotificationHelper.createChannels(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val container = (application as LinkLoadApplication).container
        when (intent?.action) {
            ACTION_STOP -> {
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_SYNC -> {
                startForegroundSafe(
                    NotificationHelper.buildProgressNotification(
                        context = this,
                        downloadId = 0L,
                        title = "LinkLoad downloads active",
                        downloadedBytes = 0L,
                        totalBytes = -1L,
                        speedBytesPerSec = 0L,
                        activeCount = 1,
                    ),
                )
                observeActiveTransfers(container)
                container.downloadQueueManager.kickQueue()
            }
        }
        return START_NOT_STICKY
    }

    private fun observeActiveTransfers(container: com.linkload.downloader.AppContainer) {
        serviceScope.launch {
            container.downloadQueueManager.activeTransfers.collectLatest { map ->
                if (map.isEmpty()) {
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                    return@collectLatest
                }
                val (id, telemetry) = map.entries.first()
                val notification = NotificationHelper.buildProgressNotification(
                    context = this@LinkLoadDownloadService,
                    downloadId = id,
                    title = telemetry.fileName,
                    downloadedBytes = telemetry.downloadedBytes,
                    totalBytes = telemetry.totalBytes,
                    speedBytesPerSec = telemetry.speedBytesPerSec,
                    activeCount = map.size,
                )
                startForegroundSafe(notification)
            }
        }
    }

    private fun startForegroundSafe(notification: android.app.Notification) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                ServiceCompat.startForeground(
                    this,
                    NotificationHelper.FOREGROUND_NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
                )
            } else {
                startForeground(NotificationHelper.FOREGROUND_NOTIFICATION_ID, notification)
            }
        } catch (_: Exception) {
            // Android 12+ may restrict background FGS start if app wasn't foregrounded; queue still runs.
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_SYNC = "com.linkload.downloader.action.SYNC"
        const val ACTION_STOP = "com.linkload.downloader.action.STOP"

        fun start(context: Context) {
            val intent = Intent(context, LinkLoadDownloadService::class.java).apply {
                action = ACTION_SYNC
            }
            try {
                ContextCompat.startForegroundService(context, intent)
            } catch (_: Exception) {
                // Gracefully degrade if OS disallows starting FGS from current lifecycle state
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, LinkLoadDownloadService::class.java).apply {
                action = ACTION_STOP
            }
            try {
                context.startService(intent)
            } catch (_: Exception) {
                // Ignored if service is not running
            }
        }
    }
}
