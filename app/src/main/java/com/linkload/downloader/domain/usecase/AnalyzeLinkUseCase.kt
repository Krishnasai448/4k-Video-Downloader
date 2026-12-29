package com.linkload.downloader.domain.usecase

import com.linkload.downloader.domain.model.AnalysisStatus
import com.linkload.downloader.domain.model.LinkAnalysisResult
import com.linkload.downloader.domain.model.MediaMetadata
import com.linkload.downloader.domain.model.MediaType
import com.linkload.downloader.domain.model.PlatformType
import com.linkload.downloader.platform.PlatformHandler
import com.linkload.downloader.platform.facebook.FacebookHandler
import com.linkload.downloader.platform.instagram.InstagramHandler
import com.linkload.downloader.platform.xplatform.XPlatformHandler
import com.linkload.downloader.platform.youtube.YouTubeHandler
import com.linkload.downloader.util.MediaTypeResolver
import com.linkload.downloader.util.UrlSecurityValidator
import com.linkload.downloader.util.UrlValidationResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class AnalyzeLinkUseCase(
    private val httpClient: OkHttpClient,
    private val platformHandlers: List<PlatformHandler> = listOf(
        InstagramHandler(),
        FacebookHandler(),
        XPlatformHandler(),
        YouTubeHandler(),
    ),
    private val allowPrivateHostsForTesting: Boolean = false,
) {

    /**
     * Fast offline classification (no network) used for instant UI feedback while typing/pasting.
     */
    fun classifyLocally(rawUrl: String): LinkAnalysisResult {
        return when (val validation = UrlSecurityValidator.validate(rawUrl, allowPrivateHostsForTesting)) {
            is UrlValidationResult.Invalid -> LinkAnalysisResult(
                originalUrl = rawUrl.trim(),
                status = if (validation.isUnsupportedScheme) AnalysisStatus.UNSUPPORTED_URL else AnalysisStatus.INVALID_URL,
                statusMessage = validation.reason,
                canDownloadDirectly = false,
                canImportOwnedMedia = false,
            )
            is UrlValidationResult.Valid -> {
                val url = validation.url
                val handler = platformHandlers.firstOrNull { it.canHandle(url.host) }
                if (handler != null) {
                    handler.buildAnalysis(url)
                } else if (MediaTypeResolver.hasDirectMediaExtension(url.path)) {
                    val format = MediaTypeResolver.resolve(null, url.path)
                    LinkAnalysisResult(
                        originalUrl = rawUrl.trim(),
                        normalizedUrl = url.normalizedUrl,
                        domain = url.host,
                        platform = PlatformType.DIRECT_MEDIA,
                        status = AnalysisStatus.DIRECT_MEDIA_DOWNLOADABLE,
                        statusMessage = "Media detected. Checking available file information…",
                        canDownloadDirectly = false, // Requires HTTP probe confirmation first
                        canImportOwnedMedia = true,
                        metadata = MediaMetadata(
                            title = UrlSecurityValidator.sanitizeFileName(url.path.substringAfterLast('/'), "media_file"),
                            mimeType = format?.mimeType,
                            mediaType = format?.mediaType ?: MediaType.UNKNOWN,
                            container = format?.container,
                            resolvedUrl = url.normalizedUrl,
                        ),
                    )
                } else {
                    LinkAnalysisResult(
                        originalUrl = rawUrl.trim(),
                        normalizedUrl = url.normalizedUrl,
                        domain = url.host,
                        platform = PlatformType.WEB_LINK,
                        status = AnalysisStatus.PLATFORM_PREVIEW_AVAILABLE,
                        statusMessage = "Checking whether this link points directly to an authorized downloadable media file…",
                        canDownloadDirectly = false,
                        canImportOwnedMedia = true,
                        metadata = MediaMetadata(resolvedUrl = url.normalizedUrl),
                    )
                }
            }
        }
    }

    /**
     * Full analysis: validates URL, checks platform handlers (never scrapes social platforms),
     * and probes direct media headers safely with redirect validation.
     */
    suspend fun execute(rawUrl: String): LinkAnalysisResult = withContext(Dispatchers.IO) {
        val local = classifyLocally(rawUrl)
        if (local.status == AnalysisStatus.INVALID_URL || local.status == AnalysisStatus.UNSUPPORTED_URL) {
            return@withContext local
        }
        // Known social platforms: DO NOT probe/scrape endpoints; return compliant handler result.
        if (local.platform in setOf(
                PlatformType.INSTAGRAM,
                PlatformType.FACEBOOK,
                PlatformType.X_TWITTER,
                PlatformType.YOUTUBE,
            )
        ) {
            return@withContext local
        }

        val startUrl = local.normalizedUrl ?: return@withContext local
        probeDirectMediaUrl(originalUrl = rawUrl.trim(), startUrl = startUrl)
    }

    private fun probeDirectMediaUrl(originalUrl: String, startUrl: String): LinkAnalysisResult {
        var currentUrl = startUrl
        val maxRedirects = 5

        try {
            repeat(maxRedirects + 1) { hop ->
                val validation = UrlSecurityValidator.validate(currentUrl, allowPrivateHostsForTesting)
                if (validation is UrlValidationResult.Invalid) {
                    return LinkAnalysisResult(
                        originalUrl = originalUrl,
                        normalizedUrl = currentUrl,
                        platform = PlatformType.WEB_LINK,
                        status = AnalysisStatus.UNSUPPORTED_URL,
                        statusMessage = "Redirect blocked: ${validation.reason}",
                    )
                }

                // First try lightweight HEAD; fall back to Range: bytes=0-0 GET if HEAD isn't allowed
                val headReq = Request.Builder()
                    .url(currentUrl)
                    .head()
                    .header("User-Agent", "LinkLoad/1.0 (Authorized Direct Media Client)")
                    .build()

                val response = try {
                    httpClient.newCall(headReq).execute()
                } catch (e: IOException) {
                    throw e
                }

                response.use { resp ->
                    if (resp.code in 300..399) {
                        val location = resp.header("Location")
                            ?: return buildHttpErrorResult(originalUrl, currentUrl, resp.code)
                        val resolved = resp.request.url.resolve(location)?.toString()
                            ?: return LinkAnalysisResult(
                                originalUrl = originalUrl,
                                normalizedUrl = currentUrl,
                                status = AnalysisStatus.INVALID_URL,
                                statusMessage = "Server returned an invalid redirect location.",
                                httpStatusCode = resp.code,
                            )
                        currentUrl = resolved
                        if (hop == maxRedirects) {
                            return LinkAnalysisResult(
                                originalUrl = originalUrl,
                                normalizedUrl = currentUrl,
                                status = AnalysisStatus.NETWORK_ERROR,
                                statusMessage = "Too many redirects while validating this URL.",
                                httpStatusCode = resp.code,
                            )
                        }
                        return@repeat
                    }

                    if (resp.code == 405 || resp.code == 501) {
                        return probeWithRangeGet(originalUrl, currentUrl)
                    }

                    if (!resp.isSuccessful) {
                        return buildHttpErrorResult(originalUrl, currentUrl, resp.code)
                    }

                    return buildVerifiedMediaResult(originalUrl, currentUrl, resp, isFromRangeProbe = false)
                }
            }
        } catch (_: SocketTimeoutException) {
            return LinkAnalysisResult(
                originalUrl = originalUrl,
                normalizedUrl = currentUrl,
                platform = PlatformType.DIRECT_MEDIA,
                status = AnalysisStatus.NETWORK_ERROR,
                statusMessage = "The server timed out while checking this link. Please try again.",
            )
        } catch (_: UnknownHostException) {
            return LinkAnalysisResult(
                originalUrl = originalUrl,
                normalizedUrl = currentUrl,
                platform = PlatformType.WEB_LINK,
                status = AnalysisStatus.NETWORK_ERROR,
                statusMessage = "Could not reach this host. Check the URL and your internet connection.",
            )
        } catch (e: IOException) {
            return LinkAnalysisResult(
                originalUrl = originalUrl,
                normalizedUrl = currentUrl,
                platform = PlatformType.WEB_LINK,
                status = AnalysisStatus.NETWORK_ERROR,
                statusMessage = "Network error while checking this URL: ${e.message ?: "Connection failed"}.",
            )
        }

        return LinkAnalysisResult(
            originalUrl = originalUrl,
            normalizedUrl = currentUrl,
            status = AnalysisStatus.NETWORK_ERROR,
            statusMessage = "Unable to complete link check.",
        )
    }

    private fun probeWithRangeGet(originalUrl: String, url: String): LinkAnalysisResult {
        val getReq = Request.Builder()
            .url(url)
            .get()
            .header("Range", "bytes=0-0")
            .header("User-Agent", "LinkLoad/1.0 (Authorized Direct Media Client)")
            .build()

        httpClient.newCall(getReq).execute().use { resp ->
            if (!resp.isSuccessful && resp.code != 206) {
                return buildHttpErrorResult(originalUrl, url, resp.code)
            }
            return buildVerifiedMediaResult(originalUrl, url, resp, isFromRangeProbe = true)
        }
    }

    private fun buildVerifiedMediaResult(
        originalUrl: String,
        resolvedUrl: String,
        response: Response,
        isFromRangeProbe: Boolean,
    ): LinkAnalysisResult {
        val contentType = response.header("Content-Type")
        val contentDisp = response.header("Content-Disposition")
        val acceptRanges = response.header("Accept-Ranges")
        val contentRange = response.header("Content-Range")
        val eTag = response.header("ETag")
        val totalLength = parseTotalContentLength(response.header("Content-Length"), contentRange, response.code)
        val supportsRange = response.code == 206 ||
            acceptRanges?.contains("bytes", ignoreCase = true) == true ||
            (isFromRangeProbe && !contentRange.isNullOrBlank())

        val parsedUri = UrlSecurityValidator.validate(resolvedUrl, allowPrivateHostsForTesting)
        val host = (parsedUri as? UrlValidationResult.Valid)?.url?.host
        val path = (parsedUri as? UrlValidationResult.Valid)?.url?.path

        val dispFileName = UrlSecurityValidator.extractFileNameFromContentDisposition(contentDisp)
        val resolvedFormat = MediaTypeResolver.resolve(contentType, dispFileName ?: path)

        if (resolvedFormat == null) {
            return LinkAnalysisResult(
                originalUrl = originalUrl,
                normalizedUrl = resolvedUrl,
                domain = host,
                platform = PlatformType.WEB_LINK,
                status = AnalysisStatus.DOWNLOAD_PERMISSION_UNAVAILABLE,
                statusMessage = "This URL returned '${contentType ?: "unknown content"}' rather than a supported direct media file. LinkLoad does not scrape webpages.",
                canDownloadDirectly = false,
                canImportOwnedMedia = true,
                httpStatusCode = response.code,
                metadata = MediaMetadata(
                    mimeType = contentType,
                    resolvedUrl = resolvedUrl,
                ),
            )
        }

        val rawName = dispFileName ?: path?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
        val fileName = UrlSecurityValidator.sanitizeFileName(
            rawName = rawName,
            fallbackBase = "linkload_${resolvedFormat.mediaType.displayName.lowercase()}",
            extension = resolvedFormat.extension,
        )

        val (qualities, qualityNote) = MediaTypeResolver.buildHonestQualityOptions(
            downloadUrl = resolvedUrl,
            mimeType = resolvedFormat.mimeType,
            container = resolvedFormat.container,
            codec = null, // Not exposed by HTTP headers alone; probed locally if available
            fileSizeBytes = totalLength.takeIf { it > 0L },
            width = null,
            height = null,
            isAudioOnly = resolvedFormat.mediaType == MediaType.AUDIO,
        )

        return LinkAnalysisResult(
            originalUrl = originalUrl,
            normalizedUrl = resolvedUrl,
            domain = host,
            platform = PlatformType.DIRECT_MEDIA,
            status = AnalysisStatus.AUTHORIZED_MEDIA_SOURCE,
            statusMessage = "Authorized media source detected. Original quality is available.",
            canDownloadDirectly = true,
            canImportOwnedMedia = false,
            httpStatusCode = response.code,
            metadata = MediaMetadata(
                title = fileName,
                contentSubtype = resolvedFormat.container,
                mimeType = resolvedFormat.mimeType,
                mediaType = resolvedFormat.mediaType,
                contentLengthBytes = totalLength.takeIf { it >= 0L },
                supportsByteRanges = supportsRange,
                container = resolvedFormat.container,
                eTag = eTag,
                suggestedFileName = fileName,
                resolvedUrl = resolvedUrl,
            ),
            availableQualities = qualities,
            highestQualityNote = qualityNote,
        )
    }

    private fun parseTotalContentLength(contentLengthHeader: String?, contentRange: String?, code: Int): Long {
        if (code == 206 && !contentRange.isNullOrBlank()) {
            val totalStr = contentRange.substringAfter('/', missingDelimiterValue = "").trim()
            totalStr.toLongOrNull()?.let { return it }
        }
        return contentLengthHeader?.trim()?.toLongOrNull() ?: -1L
    }

    private fun buildHttpErrorResult(originalUrl: String, resolvedUrl: String, code: Int): LinkAnalysisResult {
        val (status, message) = when (code) {
            401, 403 -> AnalysisStatus.PRIVATE_OR_RESTRICTED to "Access denied (HTTP $code). This source does not provide an authorized download method."
            404, 410 -> AnalysisStatus.NETWORK_ERROR to "Media not found or URL has expired (HTTP $code)."
            429 -> AnalysisStatus.NETWORK_ERROR to "Source server is rate-limiting requests (HTTP 429). Please wait and try again."
            in 500..599 -> AnalysisStatus.NETWORK_ERROR to "The source server encountered an error (HTTP $code)."
            else -> AnalysisStatus.DOWNLOAD_PERMISSION_UNAVAILABLE to "Unexpected server response (HTTP $code). Download unavailable."
        }
        val host = (UrlSecurityValidator.validate(resolvedUrl, allowPrivateHostsForTesting) as? UrlValidationResult.Valid)?.url?.host
        return LinkAnalysisResult(
            originalUrl = originalUrl,
            normalizedUrl = resolvedUrl,
            domain = host,
            platform = PlatformType.WEB_LINK,
            status = status,
            statusMessage = message,
            canDownloadDirectly = false,
            canImportOwnedMedia = true,
            httpStatusCode = code,
        )
    }
}
