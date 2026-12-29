package com.linkload.downloader.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.linkload.downloader.LinkLoadApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Restores unfinished authorized downloads after device reboot by marking interrupted
 * transfers as PAUSED so the user can resume cleanly when connectivity is ready.
 */
class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val repo = (context.applicationContext as? LinkLoadApplication)?.container?.downloadRepository
                repo?.getUnfinishedDownloads()?.forEach { item ->
                    repo.updateProgress(
                        id = item.id,
                        status = com.linkload.downloader.domain.model.DownloadStatus.PAUSED,
                        downloadedBytes = item.downloadedBytes,
                        fileSize = item.fileSize,
                        errorMessage = "Paused after device restart — tap Resume to continue.",
                    )
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
