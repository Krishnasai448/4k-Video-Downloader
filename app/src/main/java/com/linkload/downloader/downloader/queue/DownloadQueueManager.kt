package com.linkload.downloader.downloader.queue

import android.content.Context
import com.linkload.downloader.data.preferences.SettingsPreferences
import com.linkload.downloader.data.repository.DownloadRepository
import com.linkload.downloader.domain.model.DownloadItem
import com.linkload.downloader.domain.model.DownloadStatus
import com.linkload.downloader.domain.model.MediaType
import com.linkload.downloader.domain.model.PlatformType
import com.linkload.downloader.domain.model.QualityOption
import com.linkload.downloader.downloader.engine.DirectMediaDownloader
import com.linkload.downloader.downloader.engine.DownloadEngineResult
import com.linkload.downloader.downloader.network.NetworkStatusHelper
import com.linkload.downloader.downloader.storage.MediaStorageManager
import com.linkload.downloader.service.LinkLoadDownloadService
import com.linkload.downloader.service.NotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

data class TransferTelemetry(
    val downloadId: Long,
    val fileName: String,
    val downloadedBytes: Long,
    val totalBytes: Long,
    val speedBytesPerSec: Long,
    val etaSeconds: Long?,
)

sealed class EnqueueResult {
    data class Enqueued(val downloadId: Long) : EnqueueResult()
    data class DuplicateCompleted(val existing: DownloadItem) : EnqueueResult()
    data class DuplicateActive(val existing: DownloadItem) : EnqueueResult()
    data class Blocked(val reason: String) : EnqueueResult()
}

class DownloadQueueManager(
    private val context: Context,
    private val repository: DownloadRepository,
    private val settings: SettingsPreferences,
    private val downloader: DirectMediaDownloader,
    private val storageManager: MediaStorageManager,
    private val networkHelper: NetworkStatusHelper,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _activeTransfers = MutableStateFlow<Map<Long, TransferTelemetry>>(emptyMap())
    val activeTransfers: StateFlow<Map<Long, TransferTelemetry>> = _activeTransfers.asStateFlow()

    private val pauseFlags = ConcurrentHashMap<Long, AtomicBoolean>()
    private val cancelFlags = ConcurrentHashMap<Long, AtomicBoolean>()
    private val activeJobs = ConcurrentHashMap<Long, Job>()

    suspend fun enqueueDownload(
        sourceUrl: String,
        fileName: String,
        quality: QualityOption,
        mediaType: MediaType,
        supportsRange: Boolean,
        eTag: String?,
        allowDuplicate: Boolean = false,
    ): EnqueueResult {
        if (!allowDuplicate) {
            repository.findActiveDuplicate(sourceUrl)?.let { return EnqueueResult.DuplicateActive(it) }
            repository.findCompletedDuplicate(sourceUrl)?.let { return EnqueueResult.DuplicateCompleted(it) }
        }

        val currentSettings = settings.current()
        if (currentSettings.wifiOnly && !networkHelper.isUnmeteredOrWifi()) {
            val id = repository.createDownload(
                DownloadItem(
                    sourceUrl = sourceUrl,
                    sourcePlatform = PlatformType.DIRECT_MEDIA,
                    fileName = fileName,
                    mimeType = quality.mimeType ?: "application/octet-stream",
                    mediaType = mediaType,
                    fileSize = quality.fileSizeBytes ?: -1L,
                    resolutionWidth = quality.width,
                    resolutionHeight = quality.height,
                    downloadStatus = DownloadStatus.PAUSED,
                    errorMessage = "Waiting for Wi-Fi (Wi-Fi-only preference is enabled).",
                    supportsRange = supportsRange,
                    eTag = eTag,
                ),
            )
            return EnqueueResult.Enqueued(id)
        }

        val id = repository.createDownload(
            DownloadItem(
                sourceUrl = sourceUrl,
                sourcePlatform = PlatformType.DIRECT_MEDIA,
                fileName = fileName,
                mimeType = quality.mimeType ?: "application/octet-stream",
                mediaType = mediaType,
                fileSize = quality.fileSizeBytes ?: -1L,
                resolutionWidth = quality.width,
                resolutionHeight = quality.height,
                downloadStatus = DownloadStatus.QUEUED,
                supportsRange = supportsRange,
                eTag = eTag,
            ),
        )
        kickQueue()
        LinkLoadDownloadService.start(context)
        return EnqueueResult.Enqueued(id)
    }

    fun kickQueue() {
        scope.launch {
            val currentSettings = settings.current()
            if (currentSettings.wifiOnly && !networkHelper.isUnmeteredOrWifi()) return@launch
            val maxConcurrent = currentSettings.simultaneousDownloads.coerceIn(1, 4)
            val slotsFree = (maxConcurrent - activeJobs.size).coerceAtLeast(0)
            if (slotsFree == 0) return@launch

            val pending = repository.getUnfinishedDownloads()
                .filter { it.id !in activeJobs.keys }
                .take(slotsFree)

            pending.forEach { item -> startWorker(item) }
        }
    }

    private fun startWorker(item: DownloadItem) {
        val pauseFlag = AtomicBoolean(false)
        val cancelFlag = AtomicBoolean(false)
        pauseFlags[item.id] = pauseFlag
        cancelFlags[item.id] = cancelFlag

        val job = scope.launch {
            try {
                val partialFile = storageManager.getPartialFile(item.id)
                val existingBytes = if (partialFile.exists()) partialFile.length() else 0L
                repository.updateProgress(item.id, DownloadStatus.DOWNLOADING, existingBytes, item.fileSize)

                _activeTransfers.update { current ->
                    current + (
                        item.id to TransferTelemetry(
                            downloadId = item.id,
                            fileName = item.fileName,
                            downloadedBytes = existingBytes,
                            totalBytes = item.fileSize,
                            speedBytesPerSec = 0L,
                            etaSeconds = null,
                        )
                        )
                }

                val currentSettings = settings.current()
                var lastDbPersist = 0L
                val result = downloader.download(
                    sourceUrl = item.sourceUrl,
                    destinationFile = partialFile,
                    preferredFileName = if (currentSettings.autoFileNaming) item.fileName else null,
                    expectedETag = item.eTag,
                    pauseFlag = pauseFlag,
                    cancelFlag = cancelFlag,
                    onProgress = { progress ->
                        _activeTransfers.update { map ->
                            map + (
                                item.id to TransferTelemetry(
                                    downloadId = item.id,
                                    fileName = item.fileName,
                                    downloadedBytes = progress.downloadedBytes,
                                    totalBytes = progress.totalBytes,
                                    speedBytesPerSec = progress.speedBytesPerSec,
                                    etaSeconds = progress.etaSeconds,
                                )
                                )
                        }
                        val now = System.currentTimeMillis()
                        if (now - lastDbPersist >= 600L) {
                            lastDbPersist = now
                            scope.launch {
                                repository.updateProgress(
                                    id = item.id,
                                    status = DownloadStatus.DOWNLOADING,
                                    downloadedBytes = progress.downloadedBytes,
                                    fileSize = progress.totalBytes,
                                )
                            }
                        }
                    },
                )

                when (result) {
                    is DownloadEngineResult.Success -> {
                        val saved = storageManager.commitToMediaStore(
                            sourceFile = result.file,
                            desiredFileName = result.resolvedFileName,
                            mimeType = result.mimeType,
                            mediaType = result.mediaType,
                            folderPreference = currentSettings.downloadLocation,
                        )
                        repository.markCompleted(
                            id = item.id,
                            bytes = saved.sizeBytes,
                            fileUri = saved.uriString,
                            filePath = saved.filePath,
                            mimeType = result.mimeType,
                            width = saved.width,
                            height = saved.height,
                            checksum = saved.checksumSha256,
                        )
                        if (currentSettings.notificationsEnabled) {
                            NotificationHelper.showCompletedNotification(
                                context = context,
                                downloadId = item.id,
                                fileName = result.resolvedFileName,
                                sizeBytes = saved.sizeBytes,
                                success = true,
                            )
                        }
                    }
                    is DownloadEngineResult.Paused -> {
                        repository.updateProgress(
                            id = item.id,
                            status = DownloadStatus.PAUSED,
                            downloadedBytes = result.downloadedBytes,
                            fileSize = result.totalBytes,
                            errorMessage = null,
                        )
                    }
                    is DownloadEngineResult.Cancelled -> {
                        partialFile.delete()
                        repository.updateProgress(
                            id = item.id,
                            status = DownloadStatus.CANCELLED,
                            downloadedBytes = 0L,
                            fileSize = item.fileSize,
                            errorMessage = "Cancelled by user.",
                        )
                        repository.removeFromQueue(item.id)
                    }
                    is DownloadEngineResult.Error -> {
                        repository.updateProgress(
                            id = item.id,
                            status = DownloadStatus.FAILED,
                            downloadedBytes = result.partialBytes,
                            fileSize = item.fileSize,
                            errorMessage = result.message,
                        )
                        if (currentSettings.notificationsEnabled) {
                            NotificationHelper.showCompletedNotification(
                                context = context,
                                downloadId = item.id,
                                fileName = item.fileName,
                                sizeBytes = item.fileSize,
                                success = false,
                                errorMessage = result.message,
                            )
                        }
                    }
                }
            } finally {
                pauseFlags.remove(item.id)
                cancelFlags.remove(item.id)
                activeJobs.remove(item.id)
                _activeTransfers.update { it - item.id }
                delay(100)
                kickQueue()
            }
        }
        activeJobs[item.id] = job
    }

    fun pauseDownload(id: Long) {
        pauseFlags[id]?.set(true)
        scope.launch {
            if (id !in activeJobs.keys) {
                val item = repository.getById(id) ?: return@launch
                if (item.downloadStatus == DownloadStatus.QUEUED) {
                    repository.updateProgress(id, DownloadStatus.PAUSED, item.downloadedBytes, item.fileSize)
                }
            }
        }
    }

    fun resumeDownload(id: Long) {
        scope.launch {
            val item = repository.getById(id) ?: return@launch
            val currentSettings = settings.current()
            if (currentSettings.wifiOnly && !networkHelper.isUnmeteredOrWifi()) {
                repository.updateProgress(
                    id,
                    DownloadStatus.PAUSED,
                    item.downloadedBytes,
                    item.fileSize,
                    "Connect to Wi-Fi to resume (Wi-Fi-only enabled).",
                )
                return@launch
            }
            repository.updateProgress(id, DownloadStatus.QUEUED, item.downloadedBytes, item.fileSize, null)
            kickQueue()
            LinkLoadDownloadService.start(context)
        }
    }

    fun cancelDownload(id: Long) {
        cancelFlags[id]?.set(true)
        scope.launch {
            if (id !in activeJobs.keys) {
                storageManager.getPartialFile(id).delete()
                val item = repository.getById(id) ?: return@launch
                repository.updateProgress(id, DownloadStatus.CANCELLED, 0L, item.fileSize, "Cancelled by user.")
                repository.removeFromQueue(id)
            }
        }
    }

    fun retryDownload(id: Long) {
        scope.launch {
            val item = repository.getById(id) ?: return@launch
            repository.markQueueRetry(id, 1)
            repository.updateProgress(id, DownloadStatus.QUEUED, item.downloadedBytes, item.fileSize, null)
            kickQueue()
            LinkLoadDownloadService.start(context)
        }
    }

    fun deleteItem(item: DownloadItem, deleteFile: Boolean = true) {
        cancelFlags[item.id]?.set(true)
        scope.launch {
            storageManager.getPartialFile(item.id).delete()
            if (deleteFile) {
                storageManager.deleteStoredMedia(item.fileUri, item.filePath)
            }
            repository.deleteById(item.id)
        }
    }
}
