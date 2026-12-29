package com.linkload.downloader.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.linkload.downloader.LinkLoadApplication

class DownloadActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val downloadId = intent.getLongExtra(EXTRA_DOWNLOAD_ID, -1L)
        if (downloadId <= 0L) return
        val manager = (context.applicationContext as? LinkLoadApplication)?.container?.downloadQueueManager
            ?: return

        when (intent.action) {
            ACTION_PAUSE -> manager.pauseDownload(downloadId)
            ACTION_CANCEL -> manager.cancelDownload(downloadId)
            ACTION_RESUME -> manager.resumeDownload(downloadId)
        }
    }

    companion object {
        const val ACTION_PAUSE = "com.linkload.downloader.notif.PAUSE"
        const val ACTION_RESUME = "com.linkload.downloader.notif.RESUME"
        const val ACTION_CANCEL = "com.linkload.downloader.notif.CANCEL"
        const val EXTRA_DOWNLOAD_ID = "extra_download_id"
    }
}
