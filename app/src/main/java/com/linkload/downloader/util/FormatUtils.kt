package com.linkload.downloader.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

object FormatUtils {
    private val URL_REGEX = Regex("https?://[^\\s<>\"'\\)\\]]+", RegexOption.IGNORE_CASE)

    fun extractUrlsFromText(sharedText: String?): List<String> {
        if (sharedText.isNullOrBlank()) return emptyList()
        return URL_REGEX.findAll(sharedText)
            .map { it.value.trimEnd('.', ',', ';', '!', '?') }
            .distinct()
            .toList()
    }

    fun formatBytes(bytes: Long): String {
        if (bytes < 0L) return "Unknown size"
        if (bytes < 1024L) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
        val mb = kb / 1024.0
        if (mb < 1024.0) return String.format(Locale.US, "%.2f MB", mb)
        val gb = mb / 1024.0
        return String.format(Locale.US, "%.2f GB", gb)
    }

    fun formatSpeed(bytesPerSec: Long): String {
        if (bytesPerSec <= 0L) return "—"
        return "${formatBytes(bytesPerSec)}/s"
    }

    fun formatEta(seconds: Long?): String {
        if (seconds == null || seconds < 0L) return "—"
        if (seconds < 60L) return "${seconds}s left"
        val mins = seconds / 60L
        val secs = seconds % 60L
        if (mins < 60L) return "${mins}m ${secs}s left"
        val hrs = mins / 60L
        val remMins = mins % 60L
        return "${hrs}h ${remMins}m left"
    }

    fun formatDuration(durationMs: Long?): String {
        if (durationMs == null || durationMs <= 0L) return "—"
        val totalSecs = durationMs / 1000L
        val mins = totalSecs / 60L
        val secs = totalSecs % 60L
        val hrs = mins / 60L
        return if (hrs > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hrs, mins % 60L, secs)
        } else {
            String.format(Locale.US, "%d:%02d", mins, secs)
        }
    }

    fun formatDate(timestampMillis: Long): String {
        val sdf = SimpleDateFormat("MMM d, yyyy • HH:mm", Locale.US)
        return sdf.format(Date(timestampMillis))
    }

    fun formatResolution(width: Int?, height: Int?): String? {
        if (width == null || height == null || width <= 0 || height <= 0) return null
        val shortEdge = minOf(width, height)
        val tier = when {
            shortEdge >= 2160 || maxOf(width, height) >= 3840 -> "4K"
            shortEdge >= 1440 || maxOf(width, height) >= 2560 -> "2K"
            shortEdge >= 1080 || maxOf(width, height) >= 1920 -> "1080p"
            shortEdge >= 720 -> "720p"
            shortEdge >= 480 -> "480p"
            else -> "${shortEdge}p"
        }
        return "$tier (${width}×${height})"
    }

    fun resolutionLabelForHeight(height: Int): String {
        val h = abs(height)
        return when {
            h >= 2160 -> "4K — 2160p"
            h >= 1440 -> "2K — 1440p"
            h >= 1080 -> "Full HD — 1080p"
            h >= 720 -> "HD — 720p"
            h >= 480 -> "SD — 480p"
            else -> "${h}p"
        }
    }
}
