package com.linkload.downloader.util

import com.linkload.downloader.domain.model.MediaType
import com.linkload.downloader.domain.model.QualityOption
import java.util.Locale

data class ResolvedMediaFormat(
    val mimeType: String,
    val extension: String,
    val mediaType: MediaType,
    val container: String,
)

object MediaTypeResolver {

    private val MIME_TO_FORMAT = mapOf(
        "video/mp4" to ResolvedMediaFormat("video/mp4", "mp4", MediaType.VIDEO, "MP4"),
        "video/webm" to ResolvedMediaFormat("video/webm", "webm", MediaType.VIDEO, "WebM"),
        "video/quicktime" to ResolvedMediaFormat("video/quicktime", "mov", MediaType.VIDEO, "MOV"),
        "video/x-matroska" to ResolvedMediaFormat("video/x-matroska", "mkv", MediaType.VIDEO, "MKV"),
        "image/jpeg" to ResolvedMediaFormat("image/jpeg", "jpg", MediaType.IMAGE, "JPEG"),
        "image/jpg" to ResolvedMediaFormat("image/jpeg", "jpg", MediaType.IMAGE, "JPEG"),
        "image/png" to ResolvedMediaFormat("image/png", "png", MediaType.IMAGE, "PNG"),
        "image/webp" to ResolvedMediaFormat("image/webp", "webp", MediaType.IMAGE, "WebP"),
        "image/gif" to ResolvedMediaFormat("image/gif", "gif", MediaType.IMAGE, "GIF"),
        "audio/mpeg" to ResolvedMediaFormat("audio/mpeg", "mp3", MediaType.AUDIO, "MP3"),
        "audio/mp3" to ResolvedMediaFormat("audio/mpeg", "mp3", MediaType.AUDIO, "MP3"),
        "audio/mp4" to ResolvedMediaFormat("audio/mp4", "m4a", MediaType.AUDIO, "M4A"),
        "audio/x-m4a" to ResolvedMediaFormat("audio/mp4", "m4a", MediaType.AUDIO, "M4A"),
        "audio/wav" to ResolvedMediaFormat("audio/wav", "wav", MediaType.AUDIO, "WAV"),
        "audio/x-wav" to ResolvedMediaFormat("audio/wav", "wav", MediaType.AUDIO, "WAV"),
        "audio/wave" to ResolvedMediaFormat("audio/wav", "wav", MediaType.AUDIO, "WAV"),
    )

    private val EXT_TO_FORMAT = mapOf(
        "mp4" to MIME_TO_FORMAT.getValue("video/mp4"),
        "m4v" to MIME_TO_FORMAT.getValue("video/mp4"),
        "webm" to MIME_TO_FORMAT.getValue("video/webm"),
        "mov" to MIME_TO_FORMAT.getValue("video/quicktime"),
        "mkv" to MIME_TO_FORMAT.getValue("video/x-matroska"),
        "jpg" to MIME_TO_FORMAT.getValue("image/jpeg"),
        "jpeg" to MIME_TO_FORMAT.getValue("image/jpeg"),
        "png" to MIME_TO_FORMAT.getValue("image/png"),
        "webp" to MIME_TO_FORMAT.getValue("image/webp"),
        "gif" to MIME_TO_FORMAT.getValue("image/gif"),
        "mp3" to MIME_TO_FORMAT.getValue("audio/mpeg"),
        "m4a" to MIME_TO_FORMAT.getValue("audio/mp4"),
        "wav" to MIME_TO_FORMAT.getValue("audio/wav"),
    )

    val SUPPORTED_EXTENSIONS: Set<String> = EXT_TO_FORMAT.keys

    fun resolve(contentTypeHeader: String?, urlPath: String?): ResolvedMediaFormat? {
        val cleanMime = contentTypeHeader
            ?.substringBefore(';')
            ?.trim()
            ?.lowercase(Locale.ROOT)

        if (!cleanMime.isNullOrBlank()) {
            MIME_TO_FORMAT[cleanMime]?.let { return it }
            // Never accept HTML, JSON, JS, or executable types even if URL ends in .mp4
            if (cleanMime.startsWith("text/") ||
                cleanMime.contains("html") ||
                cleanMime.contains("json") ||
                cleanMime.contains("javascript") ||
                cleanMime.contains("android.package-archive")
            ) {
                return null
            }
        }

        val ext = extractExtensionFromPath(urlPath)
        if (ext != null && (cleanMime.isNullOrBlank() || cleanMime == "application/octet-stream" || cleanMime == "binary/octet-stream")) {
            EXT_TO_FORMAT[ext]?.let { return it }
        }
        return null
    }

    fun hasDirectMediaExtension(urlPath: String?): Boolean {
        val ext = extractExtensionFromPath(urlPath) ?: return false
        return ext in EXT_TO_FORMAT
    }

    fun extractExtensionFromPath(urlPath: String?): String? {
        if (urlPath.isNullOrBlank()) return null
        val pathOnly = urlPath.substringBefore('?').substringBefore('#')
        val lastSegment = pathOnly.substringAfterLast('/')
        if (!lastSegment.contains('.')) return null
        return lastSegment.substringAfterLast('.').lowercase(Locale.ROOT).takeIf { it.isNotBlank() }
    }

    /**
     * Builds honest quality options strictly from verified source metadata.
     * Never invents 4K/2K/1080p options or upscales lower-resolution sources.
     */
    fun buildHonestQualityOptions(
        downloadUrl: String,
        mimeType: String,
        container: String,
        codec: String?,
        fileSizeBytes: Long?,
        width: Int?,
        height: Int?,
        isAudioOnly: Boolean,
    ): Pair<List<QualityOption>, String?> {
        val hasGenuineResolution = width != null && height != null && width > 0 && height > 0
        val resLabel = if (hasGenuineResolution) {
            FormatUtils.formatResolution(width, height) ?: "Original"
        } else {
            "Original source"
        }
        val optionLabel = when {
            isAudioOnly -> "Original Audio"
            hasGenuineResolution -> "Original (${FormatUtils.resolutionLabelForHeight(minOf(width!!, height!!))})"
            else -> "Original / Best available"
        }
        val note = when {
            hasGenuineResolution && minOf(width!!, height!!) < 2160 && maxOf(width, height) < 3840 -> {
                "4K is not available from this source. Highest available quality: ${minOf(width, height)}p."
            }
            isAudioOnly -> "Audio-only source file preserved without re-encoding."
            !hasGenuineResolution -> "Source resolution metadata is not exposed before download. Original bytes will be preserved."
            else -> null
        }

        val options = listOf(
            QualityOption(
                id = "original",
                label = optionLabel,
                resolutionLabel = resLabel,
                width = width?.takeIf { it > 0 },
                height = height?.takeIf { it > 0 },
                mimeType = mimeType,
                container = container,
                codec = codec,
                fileSizeBytes = fileSizeBytes?.takeIf { it > 0L },
                isOriginal = true,
                isAudioOnly = isAudioOnly,
                downloadUrl = downloadUrl,
            ),
        )
        return options to note
    }
}
