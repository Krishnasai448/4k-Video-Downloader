package com.linkload.downloader.downloader.storage

import android.content.ContentValues
import android.content.Context
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.linkload.downloader.domain.model.MediaType
import com.linkload.downloader.util.UrlSecurityValidator
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest

data class SavedMediaResult(
    val uriString: String,
    val filePath: String?,
    val sizeBytes: Long,
    val checksumSha256: String,
    val width: Int?,
    val height: Int?,
)

class MediaStorageManager(private val context: Context) {

    fun partialDownloadsDir(): File {
        return File(context.filesDir, "partial_downloads").apply { mkdirs() }
    }

    fun permanentInternalDownloadsDir(): File {
        return File(context.filesDir, "downloads").apply { mkdirs() }
    }

    fun getPartialFile(downloadId: Long): File {
        return File(partialDownloadsDir(), "dl_$downloadId.part")
    }

    fun hasSufficientSpace(requiredBytes: Long): Boolean {
        val dir = context.filesDir
        val stat = StatFs(dir.absolutePath)
        val availableBytes = stat.availableBytes
        // Reserve at least 32 MB safety cushion
        val cushion = 32L * 1024L * 1024L
        return if (requiredBytes <= 0L) {
            availableBytes > cushion
        } else {
            availableBytes > requiredBytes + cushion
        }
    }

    fun availableSpaceBytes(): Long {
        return try {
            StatFs(context.filesDir.absolutePath).availableBytes
        } catch (_: Exception) {
            -1L
        }
    }

    /**
     * Commits a verified temporary file into Android MediaStore (API 29+) or app-specific
     * file storage (fallback on API <29) and cleans up the partial file.
     */
    fun commitToMediaStore(
        sourceFile: File,
        desiredFileName: String,
        mimeType: String,
        mediaType: MediaType,
        folderPreference: String,
    ): SavedMediaResult {
        val safeName = UrlSecurityValidator.sanitizeFileName(desiredFileName)
        val checksum = computeSha256(sourceFile)
        val (width, height) = probeDimensions(sourceFile, mediaType)
        val totalSize = sourceFile.length()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val (collection, relativePath) = resolveCollectionAndPath(mediaType, folderPreference)
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, safeName)
                put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val insertedUri = resolver.insert(collection, values)
            if (insertedUri != null) {
                try {
                    resolver.openOutputStream(insertedUri)?.use { out ->
                        FileInputStream(sourceFile).use { input ->
                            input.copyTo(out, bufferSize = 64 * 1024)
                        }
                    } ?: error("Failed to open MediaStore output stream")

                    val finalizeValues = ContentValues().apply {
                        put(MediaStore.MediaColumns.IS_PENDING, 0)
                    }
                    resolver.update(insertedUri, finalizeValues, null, null)
                    sourceFile.delete()
                    return SavedMediaResult(
                        uriString = insertedUri.toString(),
                        filePath = "$relativePath/$safeName",
                        sizeBytes = totalSize,
                        checksumSha256 = checksum,
                        width = width,
                        height = height,
                    )
                } catch (e: Exception) {
                    resolver.delete(insertedUri, null, null)
                    throw e
                }
            }
        }

        // Fallback for API < 29 or if MediaStore insert was unavailable
        val targetDir = permanentInternalDownloadsDir()
        var targetFile = File(targetDir, safeName)
        if (targetFile.exists()) {
            val stem = safeName.substringBeforeLast('.')
            val ext = safeName.substringAfterLast('.', missingDelimiterValue = "")
            val suffix = System.currentTimeMillis()
            targetFile = File(targetDir, if (ext.isNotBlank()) "${stem}_$suffix.$ext" else "${stem}_$suffix")
        }
        FileInputStream(sourceFile).use { input ->
            FileOutputStream(targetFile).use { out ->
                input.copyTo(out, bufferSize = 64 * 1024)
            }
        }
        sourceFile.delete()
        val providerUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            targetFile,
        )
        return SavedMediaResult(
            uriString = providerUri.toString(),
            filePath = targetFile.absolutePath,
            sizeBytes = totalSize,
            checksumSha256 = checksum,
            width = width,
            height = height,
        )
    }

    fun deleteStoredMedia(uriString: String?, filePath: String?): Boolean {
        var deleted = false
        if (!uriString.isNullOrBlank()) {
            try {
                val uri = Uri.parse(uriString)
                if (uri.scheme == "content") {
                    deleted = context.contentResolver.delete(uri, null, null) > 0
                }
            } catch (_: Exception) {
                // Ignore if already removed by user externally
            }
        }
        if (!filePath.isNullOrBlank() && filePath.startsWith(context.filesDir.absolutePath)) {
            val f = File(filePath)
            if (f.exists()) deleted = f.delete() || deleted
        }
        return deleted
    }

    fun probeDimensions(file: File, mediaType: MediaType): Pair<Int?, Int?> {
        return when (mediaType) {
            MediaType.IMAGE -> try {
                val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(file.absolutePath, opts)
                val w = opts.outWidth.takeIf { it > 0 }
                val h = opts.outHeight.takeIf { it > 0 }
                w to h
            } catch (_: Exception) {
                null to null
            }
            MediaType.VIDEO -> try {
                val retriever = MediaMetadataRetriever()
                retriever.setDataSource(file.absolutePath)
                val w = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull()
                val h = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull()
                retriever.release()
                w to h
            } catch (_: Exception) {
                null to null
            }
            else -> null to null
        }
    }

    fun probeUriDimensions(uri: Uri, mediaType: MediaType): Pair<Int?, Int?> {
        return when (mediaType) {
            MediaType.IMAGE -> try {
                val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, opts)
                }
                opts.outWidth.takeIf { it > 0 } to opts.outHeight.takeIf { it > 0 }
            } catch (_: Exception) {
                null to null
            }
            MediaType.VIDEO -> try {
                val retriever = MediaMetadataRetriever()
                retriever.setDataSource(context, uri)
                val w = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull()
                val h = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull()
                retriever.release()
                w to h
            } catch (_: Exception) {
                null to null
            }
            else -> null to null
        }
    }

    fun computeSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { input ->
            val buf = ByteArray(64 * 1024)
            var read = input.read(buf)
            while (read != -1) {
                digest.update(buf, 0, read)
                read = input.read(buf)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun resolveCollectionAndPath(mediaType: MediaType, folderPreference: String): Pair<Uri, String> {
        val subFolder = folderPreference.trim('/').substringAfterLast('/').ifBlank { "LinkLoad" }
        return if (folderPreference.startsWith("Downloads")) {
            MediaStore.Downloads.EXTERNAL_CONTENT_URI to "${Environment.DIRECTORY_DOWNLOADS}/$subFolder"
        } else {
            when (mediaType) {
                MediaType.VIDEO -> MediaStore.Video.Media.EXTERNAL_CONTENT_URI to "${Environment.DIRECTORY_MOVIES}/$subFolder"
                MediaType.IMAGE -> MediaStore.Images.Media.EXTERNAL_CONTENT_URI to "${Environment.DIRECTORY_PICTURES}/$subFolder"
                MediaType.AUDIO -> MediaStore.Audio.Media.EXTERNAL_CONTENT_URI to "${Environment.DIRECTORY_MUSIC}/$subFolder"
                MediaType.UNKNOWN -> MediaStore.Downloads.EXTERNAL_CONTENT_URI to "${Environment.DIRECTORY_DOWNLOADS}/$subFolder"
            }
        }
    }
}
