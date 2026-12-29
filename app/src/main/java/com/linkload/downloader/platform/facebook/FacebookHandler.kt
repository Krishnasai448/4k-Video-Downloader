package com.linkload.downloader.platform.facebook

import com.linkload.downloader.domain.model.AnalysisStatus
import com.linkload.downloader.domain.model.ExportGuideStep
import com.linkload.downloader.domain.model.LinkAnalysisResult
import com.linkload.downloader.domain.model.MediaMetadata
import com.linkload.downloader.domain.model.MediaType
import com.linkload.downloader.domain.model.PlatformType
import com.linkload.downloader.platform.PlatformHandler
import com.linkload.downloader.util.ValidatedUrl

class FacebookHandler : PlatformHandler {
    override val platformType: PlatformType = PlatformType.FACEBOOK
    override val supportsDirectDownload: Boolean = false
    override val supportsOwnedMediaImport: Boolean = true
    override val supportedHosts: Set<String> = setOf(
        "facebook.com",
        "www.facebook.com",
        "m.facebook.com",
        "fb.watch",
    )

    override fun buildAnalysis(url: ValidatedUrl): LinkAnalysisResult {
        val path = url.path.lowercase()
        val subtype = when {
            url.host.endsWith("fb.watch") -> "Watch Video"
            path.contains("/reel/") -> "Reel"
            path.contains("/videos/") || path.contains("/watch") -> "Video"
            path.contains("/photo") -> "Photo"
            else -> "Post"
        }
        val mediaType = when (subtype) {
            "Watch Video", "Reel", "Video" -> MediaType.VIDEO
            "Photo" -> MediaType.IMAGE
            else -> MediaType.UNKNOWN
        }
        return LinkAnalysisResult(
            originalUrl = url.normalizedUrl,
            normalizedUrl = url.normalizedUrl,
            domain = url.host,
            platform = platformType,
            status = AnalysisStatus.PLATFORM_OFFICIAL_DOWNLOAD_REQUIRED,
            statusMessage = "This is a Facebook link. Open the original post or import media you own via Facebook's official information-download workflow.",
            canDownloadDirectly = false,
            canImportOwnedMedia = true,
            metadata = MediaMetadata(
                title = "Facebook $subtype",
                contentSubtype = subtype,
                mediaType = mediaType,
                resolvedUrl = url.normalizedUrl,
            ),
            officialExportTitle = "Facebook Official Download Your Information",
            officialExportUrl = "https://www.facebook.com/dyi/",
            officialExportSteps = listOf(
                ExportGuideStep(1, "Open Facebook Settings", "Navigate to Settings & Privacy → Settings → Accounts Center → Your information and permissions."),
                ExportGuideStep(2, "Request your media", "Select 'Download your information' and pick Posts, Photos, and Videos in original quality."),
                ExportGuideStep(3, "Import into LinkLoad", "Download the official archive to your phone and use 'Import Owned Media' to organize it locally."),
            ),
        )
    }
}
