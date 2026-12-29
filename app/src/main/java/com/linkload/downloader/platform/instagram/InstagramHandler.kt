package com.linkload.downloader.platform.instagram

import com.linkload.downloader.domain.model.AnalysisStatus
import com.linkload.downloader.domain.model.ExportGuideStep
import com.linkload.downloader.domain.model.LinkAnalysisResult
import com.linkload.downloader.domain.model.MediaMetadata
import com.linkload.downloader.domain.model.MediaType
import com.linkload.downloader.domain.model.PlatformType
import com.linkload.downloader.platform.PlatformHandler
import com.linkload.downloader.util.ValidatedUrl

class InstagramHandler : PlatformHandler {
    override val platformType: PlatformType = PlatformType.INSTAGRAM
    override val supportsDirectDownload: Boolean = false
    override val supportsOwnedMediaImport: Boolean = true
    override val supportedHosts: Set<String> = setOf("instagram.com", "www.instagram.com")

    override fun buildAnalysis(url: ValidatedUrl): LinkAnalysisResult {
        val path = url.path.lowercase()
        val subtype = when {
            path.startsWith("/reel/") || path.startsWith("/reels/") -> "Reel"
            path.startsWith("/p/") -> "Post"
            path.startsWith("/tv/") -> "IGTV / Video"
            path.startsWith("/stories/") -> "Story"
            else -> "Instagram Link"
        }
        val mediaType = when (subtype) {
            "Reel", "IGTV / Video" -> MediaType.VIDEO
            else -> MediaType.UNKNOWN
        }
        val isStory = subtype == "Story"
        val status = if (isStory) {
            AnalysisStatus.PRIVATE_OR_RESTRICTED
        } else {
            AnalysisStatus.PLATFORM_OFFICIAL_DOWNLOAD_REQUIRED
        }
        return LinkAnalysisResult(
            originalUrl = url.normalizedUrl,
            normalizedUrl = url.normalizedUrl,
            domain = url.host,
            platform = platformType,
            status = status,
            statusMessage = "This is an Instagram link. Open the original post or import media you own or have permission to download.",
            canDownloadDirectly = false,
            canImportOwnedMedia = true,
            metadata = MediaMetadata(
                title = "Instagram $subtype",
                contentSubtype = subtype,
                mediaType = mediaType,
                resolvedUrl = url.normalizedUrl,
            ),
            officialExportTitle = "Instagram Official Account Download",
            officialExportUrl = "https://accountscenter.instagram.com/info_and_permissions/dyi/",
            officialExportSteps = listOf(
                ExportGuideStep(1, "Open Accounts Center", "In Instagram, go to Profile → Menu → Accounts Center → Your information and permissions."),
                ExportGuideStep(2, "Download your information", "Choose 'Download or transfer information', select your Instagram profile, and pick 'Posts' or 'Reels'."),
                ExportGuideStep(3, "Import into LinkLoad", "Once Instagram emails your archive ZIP, extract the media and tap 'Import Owned Media' in LinkLoad."),
            ),
        )
    }
}
