package com.linkload.downloader.data.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface DownloadDao {

    @Query("SELECT * FROM downloads ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<DownloadEntity>>

    @Query("SELECT * FROM downloads WHERE mediaType = :mediaType ORDER BY createdAt DESC")
    fun observeByMediaType(mediaType: String): Flow<List<DownloadEntity>>

    @Query("SELECT * FROM downloads WHERE downloadStatus IN (:statuses) ORDER BY createdAt DESC")
    fun observeByStatuses(statuses: List<String>): Flow<List<DownloadEntity>>

    @Query("SELECT * FROM downloads WHERE id = :id")
    suspend fun getById(id: Long): DownloadEntity?

    @Query("SELECT * FROM downloads WHERE sourceUrl = :sourceUrl AND downloadStatus = 'COMPLETED' LIMIT 1")
    suspend fun findCompletedByUrl(sourceUrl: String): DownloadEntity?

    @Query("SELECT * FROM downloads WHERE sourceUrl = :sourceUrl AND downloadStatus IN ('QUEUED', 'DOWNLOADING', 'PAUSED') LIMIT 1")
    suspend fun findActiveByUrl(sourceUrl: String): DownloadEntity?

    @Query("SELECT * FROM downloads WHERE downloadStatus IN ('QUEUED', 'DOWNLOADING') ORDER BY createdAt ASC")
    suspend fun getUnfinishedDownloads(): List<DownloadEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: DownloadEntity): Long

    @Update
    suspend fun update(entity: DownloadEntity)

    @Query(
        "UPDATE downloads SET downloadStatus = :status, downloadedBytes = :downloadedBytes, " +
            "fileSize = CASE WHEN :fileSize >= 0 THEN :fileSize ELSE fileSize END, " +
            "errorMessage = :errorMessage WHERE id = :id",
    )
    suspend fun updateProgress(
        id: Long,
        status: String,
        downloadedBytes: Long,
        fileSize: Long,
        errorMessage: String? = null,
    )

    @Query(
        "UPDATE downloads SET downloadStatus = 'COMPLETED', downloadedBytes = :bytes, fileSize = :bytes, " +
            "fileUri = :fileUri, filePath = :filePath, mimeType = :mimeType, " +
            "resolutionWidth = :width, resolutionHeight = :height, checksum = :checksum, " +
            "completedAt = :completedAt, errorMessage = NULL WHERE id = :id",
    )
    suspend fun markCompleted(
        id: Long,
        bytes: Long,
        fileUri: String?,
        filePath: String?,
        mimeType: String,
        width: Int?,
        height: Int?,
        checksum: String?,
        completedAt: Long,
    )

    @Query("UPDATE downloads SET fileName = :newName WHERE id = :id")
    suspend fun rename(id: Long, newName: String)

    @Query("DELETE FROM downloads WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM downloads WHERE downloadStatus IN ('COMPLETED', 'FAILED', 'CANCELLED')")
    suspend fun clearHistory()

    // Queue table operations
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun enqueue(queueItem: DownloadQueueEntity): Long

    @Query("SELECT * FROM download_queue ORDER BY priority DESC, queuePosition ASC")
    fun observeQueue(): Flow<List<DownloadQueueEntity>>

    @Query("SELECT * FROM download_queue WHERE downloadId = :downloadId LIMIT 1")
    suspend fun getQueueItem(downloadId: Long): DownloadQueueEntity?

    @Query("UPDATE download_queue SET retryCount = :retryCount, lastAttemptAt = :lastAttemptAt WHERE downloadId = :downloadId")
    suspend fun updateQueueRetry(downloadId: Long, retryCount: Int, lastAttemptAt: Long)

    @Query("DELETE FROM download_queue WHERE downloadId = :downloadId")
    suspend fun removeFromQueue(downloadId: Long)
}
