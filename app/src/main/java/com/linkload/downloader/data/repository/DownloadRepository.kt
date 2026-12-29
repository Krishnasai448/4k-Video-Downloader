package com.linkload.downloader.data.repository

import com.linkload.downloader.data.database.DownloadDao
import com.linkload.downloader.data.database.DownloadEntity
import com.linkload.downloader.data.database.DownloadQueueEntity
import com.linkload.downloader.domain.model.DownloadItem
import com.linkload.downloader.domain.model.DownloadStatus
import com.linkload.downloader.domain.model.MediaType
import com.linkload.downloader.domain.model.PlatformType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class DownloadRepository(private val dao: DownloadDao) {

    val allDownloads: Flow<List<DownloadItem>> = dao.observeAll().map { list ->
        list.map { it.toDomain() }
    }

    suspend fun getById(id: Long): DownloadItem? = dao.getById(id)?.toDomain()

    suspend fun findCompletedDuplicate(sourceUrl: String): DownloadItem? =
        dao.findCompletedByUrl(sourceUrl)?.toDomain()

    suspend fun findActiveDuplicate(sourceUrl: String): DownloadItem? =
        dao.findActiveByUrl(sourceUrl)?.toDomain()

    suspend fun getUnfinishedDownloads(): List<DownloadItem> =
        dao.getUnfinishedDownloads().map { it.toDomain() }

    suspend fun createDownload(item: DownloadItem): Long {
        val id = dao.insert(item.toEntity())
        if (item.downloadStatus == DownloadStatus.QUEUED) {
            dao.enqueue(DownloadQueueEntity(downloadId = id))
        }
        return id
    }

    suspend fun updateProgress(
        id: Long,
        status: DownloadStatus,
        downloadedBytes: Long,
        fileSize: Long,
        errorMessage: String? = null,
    ) {
        dao.updateProgress(
            id = id,
            status = status.name,
            downloadedBytes = downloadedBytes,
            fileSize = fileSize,
            errorMessage = errorMessage,
        )
    }

    suspend fun markCompleted(
        id: Long,
        bytes: Long,
        fileUri: String?,
        filePath: String?,
        mimeType: String,
        width: Int?,
        height: Int?,
        checksum: String?,
    ) {
        dao.markCompleted(
            id = id,
            bytes = bytes,
            fileUri = fileUri,
            filePath = filePath,
            mimeType = mimeType,
            width = width,
            height = height,
            checksum = checksum,
            completedAt = System.currentTimeMillis(),
        )
        dao.removeFromQueue(id)
    }

    suspend fun markQueueRetry(id: Long, retryCount: Int) {
        dao.updateQueueRetry(id, retryCount, System.currentTimeMillis())
    }

    suspend fun removeFromQueue(id: Long) = dao.removeFromQueue(id)

    suspend fun rename(id: Long, newName: String) = dao.rename(id, newName)

    suspend fun deleteById(id: Long) {
        dao.removeFromQueue(id)
        dao.deleteById(id)
    }

    suspend fun clearHistory() = dao.clearHistory()

    private fun DownloadEntity.toDomain(): DownloadItem = DownloadItem(
        id = id,
        sourceUrl = sourceUrl,
        sourcePlatform = runCatching { PlatformType.valueOf(sourcePlatform) }.getOrDefault(PlatformType.DIRECT_MEDIA),
        fileName = fileName,
        fileUri = fileUri,
        filePath = filePath,
        mimeType = mimeType,
        mediaType = runCatching { MediaType.valueOf(mediaType) }.getOrDefault(MediaType.UNKNOWN),
        fileSize = fileSize,
        downloadedBytes = downloadedBytes,
        resolutionWidth = resolutionWidth,
        resolutionHeight = resolutionHeight,
        downloadStatus = runCatching { DownloadStatus.valueOf(downloadStatus) }.getOrDefault(DownloadStatus.FAILED),
        createdAt = createdAt,
        completedAt = completedAt,
        errorMessage = errorMessage,
        checksum = checksum,
        supportsRange = supportsRange,
        eTag = eTag,
    )

    private fun DownloadItem.toEntity(): DownloadEntity = DownloadEntity(
        id = id,
        sourceUrl = sourceUrl,
        sourcePlatform = sourcePlatform.name,
        fileName = fileName,
        fileUri = fileUri,
        filePath = filePath,
        mimeType = mimeType,
        mediaType = mediaType.name,
        fileSize = fileSize,
        downloadedBytes = downloadedBytes,
        resolutionWidth = resolutionWidth,
        resolutionHeight = resolutionHeight,
        downloadStatus = downloadStatus.name,
        createdAt = createdAt,
        completedAt = completedAt,
        errorMessage = errorMessage,
        checksum = checksum,
        supportsRange = supportsRange,
        eTag = eTag,
    )
}
