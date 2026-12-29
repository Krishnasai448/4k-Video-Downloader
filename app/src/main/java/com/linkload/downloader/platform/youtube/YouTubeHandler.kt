package com.linkload.downloader.platform.youtube

import com.linkload.downloader.domain.model.AnalysisStatus
import com.linkload.downloader.domain.model.ExportGuideStep
import com.linkload.downloader.domain.model.LinkAnalysisResult
import com.linkload.downloader.domain.model.MediaMetadata
import com.linkload.downloader.domain.model.MediaType
import com.linkload.downloader.domain.model.PlatformType
import com.linkload.downloader.platform.PlatformHandler
import com.linkload.downloader.util.ValidatedUrl

class YouTubeHandler : PlatformHandler {
    override val platformType: PlatformType = PlatformType.YOUTUBE
    override val supportsDirectDownload: Boolean = false
    override val supportsOwnedMediaImport: Boolean = true
    override val supportedHosts: Set<String> = setOf(
        "youtube.com",
        "www.youtube.com",
        "m.youtube.com",
        "youtu.be",
    )

    override fun buildAnalysis(url: ValidatedUrl): LinkAnalysisResult {
        val path = url.path.lowercase()
        val subtype = when {
            path.startsWith("/shorts/") -> "Shorts"
            path.startsWith("/watch") || url.host.endsWith("youtu.be") -> "Video"
            path.startsWith("/playlist") -> "Playlist"
            path.startsWith("/live/") -> "Live Stream"
            else -> "YouTube Link"
        }
        return LinkAnalysisResult(
            originalUrl = url.normalizedUrl,
            normalizedUrl = url.normalizedUrl,
            domain = url.host,
            platform = platformType,
            status = AnalysisStatus.PLATFORM_OFFICIAL_DOWNLOAD_REQUIRED,
            statusMessage = "YouTube restricts third-party video downloads. Open YouTube or use its official download process for your own uploaded videos.",
            canDownloadDirectly = false,
            canImportOwnedMedia = true,
            metadata = MediaMetadata(
                title = "YouTube $subtype",
                contentSubtype = subtype,
                mediaType = MediaType.VIDEO,
                resolvedUrl = url.normalizedUrl,
            ),
            officialExportTitle = "YouTube Studio & Google Takeout",
            officialExportUrl = "https://studio.youtube.com/",
            officialExportSteps = listOf(
                ExportGuideStep(1, "Single uploaded video", "Open YouTube Studio → Content → tap the menu (⋮) beside your own video → Download."),
                ExportGuideStep(2, "Bulk export via Takeout", "Visit takeout.google.com, select 'YouTube and YouTube Music', and export your original uploads."),
                ExportGuideStep(3, "Import into LinkLoad", "Once saved locally, use 'Import Owned Media' to view and manage your video inside LinkLoad."),
            ),
        )
    }
}
