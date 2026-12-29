package com.linkload.downloader.downloader.engine

import com.linkload.downloader.domain.model.MediaType
import com.linkload.downloader.util.MediaTypeResolver
import com.linkload.downloader.util.UrlSecurityValidator
import com.linkload.downloader.util.UrlValidationResult
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicBoolean

data class EngineProgress(
    val downloadedBytes: Long,
    val totalBytes: Long,
    val speedBytesPerSec: Long,
    val etaSeconds: Long?,
)

sealed class DownloadEngineResult {
    data class Success(
        val file: File,
        val totalBytes: Long,
        val mimeType: String,
        val mediaType: MediaType,
        val resolvedFileName: String,
        val checksumSha256: String,
        val supportsRange: Boolean,
        val eTag: String?,
    ) : DownloadEngineResult()

    data class Paused(val downloadedBytes: Long, val totalBytes: Long) : DownloadEngineResult()
    data object Cancelled : DownloadEngineResult()
    data class Error(
        val message: String,
        val httpCode: Int? = null,
        val isRetryable: Boolean = false,
        val partialBytes: Long = 0L,
    ) : DownloadEngineResult()
}

/**
 * Pure, testable OkHttp streaming download engine supporting:
 * - Validated HTTP/HTTPS redirects (SSRF protection on every hop)
 * - HTTP 206 byte-range resume (with If-Range ETag safety)
 * - Strict MIME validation
 * - Real measured transfer speed & ETA
 * - Content-Length integrity check
 * - SHA-256 digest computation
 */
class DirectMediaDownloader(
    private val httpClient: OkHttpClient,
    private val bufferSizeBytes: Int = 64 * 1024,
    private val maxRedirects: Int = 5,
    private val allowPrivateHostsForTesting: Boolean = false,
    private val freeSpaceChecker: (Long) -> Boolean = { true },
) {

    fun download(
        sourceUrl: String,
        destinationFile: File,
        preferredFileName: String? = null,
        expectedETag: String? = null,
        pauseFlag: AtomicBoolean = AtomicBoolean(false),
        cancelFlag: AtomicBoolean = AtomicBoolean(false),
        onProgress: (EngineProgress) -> Unit = {},
    ): DownloadEngineResult {
        var currentUrl = sourceUrl
        destinationFile.parentFile?.mkdirs()

        try {
            repeat(maxRedirects + 1) { hop ->
                if (cancelFlag.get()) {
                    destinationFile.delete()
                    return DownloadEngineResult.Cancelled
                }
                if (pauseFlag.get()) {
                    return DownloadEngineResult.Paused(destinationFile.length(), -1L)
                }

                val validation = UrlSecurityValidator.validate(currentUrl, allowPrivateHostsForTesting)
                if (validation is UrlValidationResult.Invalid) {
                    return DownloadEngineResult.Error(
                        message = "Blocked URL: ${validation.reason}",
                        isRetryable = false,
                    )
                }

                val existingBytes = if (destinationFile.exists()) destinationFile.length() else 0L
                val requestBuilder = Request.Builder()
                    .url(currentUrl)
                    .get()
                    .header("User-Agent", "LinkLoad/1.0 (Authorized Direct Media Client)")

                if (existingBytes > 0L) {
                    requestBuilder.header("Range", "bytes=$existingBytes-")
                    if (!expectedETag.isNullOrBlank()) {
                        requestBuilder.header("If-Range", expectedETag)
                    }
                }

                httpClient.newCall(requestBuilder.build()).execute().use { response ->
                    // Handle redirects with validation
                    if (response.code in 300..399) {
                        val location = response.header("Location")
                            ?: return DownloadEngineResult.Error(
                                message = "Redirect response missing Location header.",
                                httpCode = response.code,
                            )
                        val nextUrl = response.request.url.resolve(location)?.toString()
                            ?: return DownloadEngineResult.Error(
                                message = "Invalid redirect target URL.",
                                httpCode = response.code,
                            )
                        currentUrl = nextUrl
                        if (hop == maxRedirects) {
                            return DownloadEngineResult.Error(
                                message = "Too many redirects while downloading media.",
                                httpCode = response.code,
                            )
                        }
                        return@repeat
                    }

                    // Range not satisfiable (416): either already complete or stale partial file
                    if (response.code == 416) {
                        destinationFile.delete()
                        return DownloadEngineResult.Error(
                            message = "Saved partial data no longer matched the server file. Retry to start fresh.",
                            httpCode = 416,
                            isRetryable = true,
                        )
                    }

                    if (!response.isSuccessful && response.code != 206) {
                        return mapHttpFailure(response.code, existingBytes)
                    }

                    val body = response.body ?: return DownloadEngineResult.Error(
                        message = "Server returned an empty response body.",
                        httpCode = response.code,
                        isRetryable = true,
                    )

                    val isResumed = response.code == 206 && existingBytes > 0L
                    val contentRange = response.header("Content-Range")
                    val contentLength = response.header("Content-Length")?.toLongOrNull() ?: body.contentLength()
                    val totalBytes = parseTotalBytes(isResumed, existingBytes, contentLength, contentRange)

                    // Check storage space before writing
                    val remainingBytes = if (totalBytes > 0L) (totalBytes - if (isResumed) existingBytes else 0L) else -1L
                    if (!freeSpaceChecker(remainingBytes)) {
                        return DownloadEngineResult.Error(
                            message = "Insufficient storage space to complete this download.",
                            isRetryable = false,
                            partialBytes = existingBytes,
                        )
                    }

                    val contentTypeHeader = response.header("Content-Type")
                    val dispHeader = response.header("Content-Disposition")
                    val dispName = UrlSecurityValidator.extractFileNameFromContentDisposition(dispHeader)
                    val path = (validation as UrlValidationResult.Valid).url.path
                    val resolvedFormat = MediaTypeResolver.resolve(contentTypeHeader, dispName ?: preferredFileName ?: path)
                        ?: return DownloadEngineResult.Error(
                            message = "Unsupported or non-media content type: ${contentTypeHeader ?: "unknown"}.",
                            httpCode = response.code,
                            isRetryable = false,
                        )

                    val resolvedName = UrlSecurityValidator.sanitizeFileName(
                        rawName = preferredFileName ?: dispName ?: path.substringAfterLast('/'),
                        fallbackBase = "linkload_${resolvedFormat.mediaType.displayName.lowercase()}",
                        extension = resolvedFormat.extension,
                    )

                    val supportsRange = response.code == 206 ||
                        response.header("Accept-Ranges")?.contains("bytes", ignoreCase = true) == true
                    val eTag = response.header("ETag") ?: expectedETag

                    val startOffset = if (isResumed) existingBytes else 0L
                    var downloaded = startOffset
                    val startTimeNs = System.nanoTime()
                    var lastEmitMs = 0L
                    var lastBytesSample = downloaded
                    var lastSampleNs = startTimeNs
                    var smoothedSpeed = 0L

                    val buffer = ByteArray(bufferSizeBytes)
                    FileOutputStream(destinationFile, isResumed).use { output ->
                        body.byteStream().use { input ->
                            while (true) {
                                if (cancelFlag.get()) {
                                    output.flush()
                                    destinationFile.delete()
                                    return DownloadEngineResult.Cancelled
                                }
                                if (pauseFlag.get()) {
                                    output.flush()
                                    return DownloadEngineResult.Paused(downloaded, totalBytes)
                                }

                                val read = input.read(buffer)
                                if (read == -1) break
                                output.write(buffer, 0, read)
                                downloaded += read

                                val nowNs = System.nanoTime()
                                val nowMs = nowNs / 1_000_000L
                                if (nowMs - lastEmitMs >= 180L) {
                                    val elapsedSec = (nowNs - lastSampleNs) / 1_000_000_000.0
                                    if (elapsedSec > 0.05) {
                                        val instantSpeed = ((downloaded - lastBytesSample) / elapsedSec).toLong()
                                        smoothedSpeed = if (smoothedSpeed == 0L) instantSpeed else ((smoothedSpeed * 0.65) + (instantSpeed * 0.35)).toLong()
                                        lastBytesSample = downloaded
                                        lastSampleNs = nowNs
                                    }
                                    val eta = if (totalBytes > 0L && smoothedSpeed > 0L) {
                                        ((totalBytes - downloaded).coerceAtLeast(0L) / smoothedSpeed)
                                    } else {
                                        null
                                    }
                                    onProgress(
                                        EngineProgress(
                                            downloadedBytes = downloaded,
                                            totalBytes = totalBytes,
                                            speedBytesPerSec = smoothedSpeed,
                                            etaSeconds = eta,
                                        ),
                                    )
                                    lastEmitMs = nowMs
                                }
                            }
                        }
                        output.flush()
                    }

                    // Integrity verification: ensure downloaded byte count matches declared total
                    val actualLength = destinationFile.length()
                    if (totalBytes > 0L && actualLength != totalBytes) {
                        return DownloadEngineResult.Error(
                            message = "File transfer incomplete: received $actualLength of $totalBytes bytes.",
                            isRetryable = true,
                            partialBytes = actualLength,
                        )
                    }

                    val checksum = computeSha256(destinationFile)
                    onProgress(
                        EngineProgress(
                            downloadedBytes = actualLength,
                            totalBytes = if (totalBytes > 0L) totalBytes else actualLength,
                            speedBytesPerSec = 0L,
                            etaSeconds = 0L,
                        ),
                    )
                    return DownloadEngineResult.Success(
                        file = destinationFile,
                        totalBytes = actualLength,
                        mimeType = resolvedFormat.mimeType,
                        mediaType = resolvedFormat.mediaType,
                        resolvedFileName = resolvedName,
                        checksumSha256 = checksum,
                        supportsRange = supportsRange,
                        eTag = eTag,
                    )
                }
            }

            return DownloadEngineResult.Error("Download could not be completed after redirects.")
        } catch (_: SocketTimeoutException) {
            return DownloadEngineResult.Error(
                message = "Connection timed out. You can retry to resume.",
                isRetryable = true,
                partialBytes = destinationFile.length(),
            )
        } catch (_: UnknownHostException) {
            return DownloadEngineResult.Error(
                message = "No internet connection or unreachable server.",
                isRetryable = true,
                partialBytes = destinationFile.length(),
            )
        } catch (e: IOException) {
            if (cancelFlag.get()) {
                destinationFile.delete()
                return DownloadEngineResult.Cancelled
            }
            if (pauseFlag.get()) {
                return DownloadEngineResult.Paused(destinationFile.length(), -1L)
            }
            return DownloadEngineResult.Error(
                message = "Transfer interrupted: ${e.message ?: "Network I/O error"}.",
                isRetryable = true,
                partialBytes = destinationFile.length(),
            )
        }
    }

    private fun parseTotalBytes(
        isResumed: Boolean,
        existingBytes: Long,
        contentLength: Long,
        contentRange: String?,
    ): Long {
        if (isResumed) {
            val fromRange = contentRange?.substringAfter('/', missingDelimiterValue = "")?.trim()?.toLongOrNull()
            if (fromRange != null && fromRange > 0L) return fromRange
            if (contentLength >= 0L) return existingBytes + contentLength
        }
        return if (contentLength >= 0L) contentLength else -1L
    }

    private fun mapHttpFailure(code: Int, partialBytes: Long): DownloadEngineResult.Error {
        return when (code) {
            401, 403 -> DownloadEngineResult.Error(
                message = "Access denied (HTTP $code). This source does not permit downloading.",
                httpCode = code,
                isRetryable = false,
                partialBytes = partialBytes,
            )
            404, 410 -> DownloadEngineResult.Error(
                message = "File not found or link expired (HTTP $code).",
                httpCode = code,
                isRetryable = false,
                partialBytes = partialBytes,
            )
            429 -> DownloadEngineResult.Error(
                message = "Server is rate-limiting requests (HTTP 429). Retry shortly.",
                httpCode = code,
                isRetryable = true,
                partialBytes = partialBytes,
            )
            in 500..599 -> DownloadEngineResult.Error(
                message = "Server error (HTTP $code). Retry when the server recovers.",
                httpCode = code,
                isRetryable = true,
                partialBytes = partialBytes,
            )
            else -> DownloadEngineResult.Error(
                message = "Download failed with HTTP status $code.",
                httpCode = code,
                isRetryable = false,
                partialBytes = partialBytes,
            )
        }
    }

    private fun computeSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(64 * 1024)
            var n = input.read(buf)
            while (n != -1) {
                digest.update(buf, 0, n)
                n = input.read(buf)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
