package com.linkload.downloader.platform

import com.linkload.downloader.domain.model.LinkAnalysisResult
import com.linkload.downloader.domain.model.PlatformType
import com.linkload.downloader.util.ValidatedUrl

/**
 * Defines explicit, compliant capabilities for each recognized platform.
 * No platform handler scrapes protected pages or bypasses platform controls.
 */
interface PlatformHandler {
    val platformType: PlatformType
    val supportsDirectDownload: Boolean
    val supportsOwnedMediaImport: Boolean
    val supportedHosts: Set<String>

    fun canHandle(host: String): Boolean {
        val lower = host.lowercase()
        return supportedHosts.any { lower == it || lower.endsWith(".$it") }
    }

    fun buildAnalysis(url: ValidatedUrl): LinkAnalysisResult
}
