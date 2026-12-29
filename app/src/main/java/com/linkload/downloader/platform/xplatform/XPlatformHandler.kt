package com.linkload.downloader.platform.xplatform

import com.linkload.downloader.domain.model.AnalysisStatus
import com.linkload.downloader.domain.model.ExportGuideStep
import com.linkload.downloader.domain.model.LinkAnalysisResult
import com.linkload.downloader.domain.model.MediaMetadata
import com.linkload.downloader.domain.model.MediaType
import com.linkload.downloader.domain.model.PlatformType
import com.linkload.downloader.platform.PlatformHandler
import com.linkload.downloader.util.ValidatedUrl

class XPlatformHandler : PlatformHandler {
    override val platformType: PlatformType = PlatformType.X_TWITTER
    override val supportsDirectDownload: Boolean = false
    override val supportsOwnedMediaImport: Boolean = true
    override val supportedHosts: Set<String> = setOf(
        "x.com",
        "www.x.com",
        "twitter.com",
        "www.twitter.com",
    )

    override fun buildAnalysis(url: ValidatedUrl): LinkAnalysisResult {
        val path = url.path.lowercase()
        val subtype = when {
            path.contains("/status/") -> "Post"
            path.contains("/spaces/") -> "Space"
            else -> "Profile / Link"
        }
        return LinkAnalysisResult(
            originalUrl = url.normalizedUrl,
            normalizedUrl = url.normalizedUrl,
            domain = url.host,
            platform = platformType,
            status = AnalysisStatus.PLATFORM_OFFICIAL_DOWNLOAD_REQUIRED,
            statusMessage = "This is an X (Twitter) link. Open the original post or import media from your own downloaded X archive.",
            canDownloadDirectly = false,
            canImportOwnedMedia = true,
            metadata = MediaMetadata(
                title = "X $subtype",
                contentSubtype = subtype,
                mediaType = MediaType.UNKNOWN,
                resolvedUrl = url.normalizedUrl,
            ),
            officialExportTitle = "X Official Archive Download",
            officialExportUrl = "https://x.com/settings/download_your_data",
            officialExportSteps = listOf(
                ExportGuideStep(1, "Request your X archive", "Open X Settings → Your account → Download an archive of your data."),
                ExportGuideStep(2, "Download archive ZIP", "Verify your identity on X and download the official ZIP once it is ready."),
                ExportGuideStep(3, "Import owned media", "Extract your media from the tweets_media folder and tap 'Import Owned Media' in LinkLoad."),
            ),
        )
    }
}
