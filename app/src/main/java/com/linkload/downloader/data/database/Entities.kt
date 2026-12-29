package com.linkload.downloader.data.database

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "downloads",
    indices = [
        Index(value = ["sourceUrl"]),
        Index(value = ["downloadStatus"]),
        Index(value = ["createdAt"]),
    ],
)
data class DownloadEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sourceUrl: String,
    val sourcePlatform: String,
    val fileName: String,
    val fileUri: String? = null,
    val filePath: String? = null,
    val mimeType: String,
    val mediaType: String,
    val fileSize: Long = -1L,
    val downloadedBytes: Long = 0L,
    val resolutionWidth: Int? = null,
    val resolutionHeight: Int? = null,
    val downloadStatus: String,
    val createdAt: Long = System.currentTimeMillis(),
    val completedAt: Long? = null,
    val errorMessage: String? = null,
    val checksum: String? = null,
    val supportsRange: Boolean = false,
    val eTag: String? = null,
)

@Entity(
    tableName = "download_queue",
    foreignKeys = [
        ForeignKey(
            entity = DownloadEntity::class,
            parentColumns = ["id"],
            childColumns = ["downloadId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["downloadId"], unique = true)],
)
data class DownloadQueueEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val downloadId: Long,
    val priority: Int = 0,
    val queuePosition: Int = 0,
    val retryCount: Int = 0,
    val lastAttemptAt: Long? = null,
)
