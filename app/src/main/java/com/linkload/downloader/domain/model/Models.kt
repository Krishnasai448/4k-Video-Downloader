package com.linkload.downloader.domain.model

enum class PlatformType(val displayName: String, val shortLabel: String) {
    INSTAGRAM("Instagram", "Instagram"),
    FACEBOOK("Facebook", "Facebook"),
    X_TWITTER("X (Twitter)", "X"),
    YOUTUBE("YouTube", "YouTube"),
    DIRECT_MEDIA("Direct Media", "Direct"),
    WEB_LINK("Web Link", "Web"),
    IMPORTED("Imported File", "Imported"),
}

enum class MediaType(val displayName: String) {
    VIDEO("Video"),
    IMAGE("Image"),
    AUDIO("Audio"),
    UNKNOWN("Unknown"),
}

enum class AnalysisStatus(val label: String) {
    DIRECT_MEDIA_DOWNLOADABLE("Direct media downloadable"),
    AUTHORIZED_MEDIA_SOURCE("Authorized media source"),
    PLATFORM_PREVIEW_AVAILABLE("Platform link — preview available"),
    PLATFORM_OFFICIAL_DOWNLOAD_REQUIRED("Platform link — official download required"),
    UNSUPPORTED_URL("Unsupported URL"),
    INVALID_URL("Invalid URL"),
    PRIVATE_OR_RESTRICTED("Private or restricted content"),
    DOWNLOAD_PERMISSION_UNAVAILABLE("Download permission unavailable"),
    NETWORK_ERROR("Network error"),
}

enum class DownloadStatus(val label: String) {
    QUEUED("Queued"),
    DOWNLOADING("Downloading"),
    PAUSED("Paused"),
    COMPLETED("Completed"),
    FAILED("Failed"),
    CANCELLED("Cancelled"),
}

enum class QualityPreference(val displayName: String) {
    BEST_AVAILABLE("Best available"),
    UHD_2160P("4K — 2160p"),
    QHD_1440P("2K — 1440p"),
    FHD_1080P("Full HD — 1080p"),
    HD_720P("HD — 720p"),
    SD_480P("SD — 480p"),
    AUDIO_ONLY("Audio only"),
}

data class QualityOption(
    val id: String,
    val label: String,
    val resolutionLabel: String,
    val width: Int? = null,
    val height: Int? = null,
    val mimeType: String? = null,
    val container: String? = null,
    val codec: String? = null,
    val fileSizeBytes: Long? = null,
    val isOriginal: Boolean = false,
    val isAudioOnly: Boolean = false,
    val downloadUrl: String,
)

data class ExportGuideStep(
    val stepNumber: Int,
    val title: String,
    val detail: String,
)

data class MediaMetadata(
    val title: String? = null,
    val contentSubtype: String? = null, // e.g. "Reel", "Post", "Shorts", "Video"
    val mimeType: String? = null,
    val mediaType: MediaType = MediaType.UNKNOWN,
    val contentLengthBytes: Long? = null,
    val supportsByteRanges: Boolean = false,
    val resolutionWidth: Int? = null,
    val resolutionHeight: Int? = null,
    val durationMs: Long? = null,
    val container: String? = null,
    val codec: String? = null,
    val eTag: String? = null,
    val suggestedFileName: String? = null,
    val resolvedUrl: String? = null,
)

data class LinkAnalysisResult(
    val originalUrl: String,
    val normalizedUrl: String? = null,
    val domain: String? = null,
    val platform: PlatformType = PlatformType.WEB_LINK,
    val status: AnalysisStatus,
    val statusMessage: String,
    val canDownloadDirectly: Boolean = false,
    val canImportOwnedMedia: Boolean = false,
    val metadata: MediaMetadata = MediaMetadata(),
    val availableQualities: List<QualityOption> = emptyList(),
    val highestQualityNote: String? = null,
    val officialExportTitle: String? = null,
    val officialExportUrl: String? = null,
    val officialExportSteps: List<ExportGuideStep> = emptyList(),
    val httpStatusCode: Int? = null,
    val analyzedAtMillis: Long = System.currentTimeMillis(),
)

data class DownloadItem(
    val id: Long = 0,
    val sourceUrl: String,
    val sourcePlatform: PlatformType,
    val fileName: String,
    val fileUri: String? = null,
    val filePath: String? = null,
    val mimeType: String,
    val mediaType: MediaType,
    val fileSize: Long = -1L,
    val downloadedBytes: Long = 0L,
    val resolutionWidth: Int? = null,
    val resolutionHeight: Int? = null,
    val downloadStatus: DownloadStatus = DownloadStatus.QUEUED,
    val createdAt: Long = System.currentTimeMillis(),
    val completedAt: Long? = null,
    val errorMessage: String? = null,
    val checksum: String? = null,
    val supportsRange: Boolean = false,
    val eTag: String? = null,
    // Ephemeral runtime transfer telemetry (never fabricated; 0 / null when idle)
    val speedBytesPerSec: Long = 0L,
    val etaSeconds: Long? = null,
)

data class AppSettings(
    val preferredQuality: QualityPreference = QualityPreference.BEST_AVAILABLE,
    val wifiOnly: Boolean = false,
    val downloadLocation: String = "Downloads/LinkLoad",
    val simultaneousDownloads: Int = 2,
    val notificationsEnabled: Boolean = true,
    val autoFileNaming: Boolean = true,
)
