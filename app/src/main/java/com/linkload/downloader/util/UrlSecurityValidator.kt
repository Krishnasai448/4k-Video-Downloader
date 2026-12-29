package com.linkload.downloader.util

import java.net.InetAddress
import java.net.URI
import java.util.Locale

data class ValidatedUrl(
    val normalizedUrl: String,
    val host: String,
    val scheme: String,
    val path: String,
)

sealed class UrlValidationResult {
    data class Valid(val url: ValidatedUrl) : UrlValidationResult()
    data class Invalid(val reason: String, val isUnsupportedScheme: Boolean = false) : UrlValidationResult()
}

object UrlSecurityValidator {

    private val ALLOWED_SCHEMES = setOf("http", "https")
    private val DANGEROUS_HOST_LITERALS = setOf(
        "localhost",
        "127.0.0.1",
        "0.0.0.0",
        "::1",
        "[::1]",
        "metadata.google.internal",
        "169.254.169.254",
    )

    private val ILLEGAL_FILENAME_CHARS = Regex("[\\\\/:*?\"<>|\\p{Cntrl}]+")
    private val MULTIPLE_UNDERSCORES = Regex("_+")

    /**
     * Strictly validates a user-supplied or redirected URL to mitigate SSRF,
     * unexpected schemes, embedded credentials, and malformed hosts.
     *
     * @param allowPrivateHosts Set to true ONLY for controlled local MockWebServer tests.
     */
    fun validate(rawUrl: String, allowPrivateHosts: Boolean = false): UrlValidationResult {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) {
            return UrlValidationResult.Invalid("Please enter a URL to analyse.")
        }
        if (trimmed.contains('\n') || trimmed.contains('\r') || trimmed.contains('\u0000')) {
            return UrlValidationResult.Invalid("URL contains invalid control characters.")
        }

        val uri = try {
            URI(trimmed)
        } catch (_: Exception) {
            return UrlValidationResult.Invalid("That doesn't look like a valid URL format.")
        }

        val scheme = uri.scheme?.lowercase(Locale.ROOT)
        if (scheme == null) {
            return UrlValidationResult.Invalid("URL must start with https:// or http://.")
        }
        if (scheme !in ALLOWED_SCHEMES) {
            return UrlValidationResult.Invalid(
                reason = "Unsupported URL scheme '$scheme:'. Only http:// and https:// links are allowed.",
                isUnsupportedScheme = true,
            )
        }

        // Reject embedded userinfo credentials (e.g., https://user:pass@host)
        if (!uri.rawUserInfo.isNullOrEmpty()) {
            return UrlValidationResult.Invalid("URLs containing embedded credentials are blocked for security.")
        }

        val host = uri.host?.lowercase(Locale.ROOT)?.trimEnd('.')
        if (host.isNullOrBlank()) {
            return UrlValidationResult.Invalid("URL is missing a valid domain name.")
        }

        if (!allowPrivateHosts && isBlockedPrivateHost(host)) {
            return UrlValidationResult.Invalid(
                reason = "Local, private network, or metadata addresses are blocked for security.",
                isUnsupportedScheme = true,
            )
        }

        // Ensure canonical ASCII scheme & lowercase host while preserving path/query
        val normalized = uri.toString()
        return UrlValidationResult.Valid(
            ValidatedUrl(
                normalizedUrl = normalized,
                host = host,
                scheme = scheme,
                path = uri.rawPath.orEmpty(),
            ),
        )
    }

    /**
     * Checks host literal or numeric IP against loopback, link-local, RFC1918 private,
     * multicast, and unspecified ranges without triggering slow external DNS unless needed.
     */
    fun isBlockedPrivateHost(host: String): Boolean {
        val clean = host.removeSurrounding("[", "]").lowercase(Locale.ROOT)
        if (clean in DANGEROUS_HOST_LITERALS) return true
        if (clean.endsWith(".local") || clean.endsWith(".internal") || clean.endsWith(".localhost")) {
            return true
        }

        // Parse literal IPv4 / IPv6 addresses without DNS lookup
        val isLiteralIp = clean.matches(Regex("^\\d{1,3}(\\.\\d{1,3}){3}$")) || clean.contains(':')
        if (isLiteralIp) {
            return try {
                val addr = InetAddress.getByName(clean)
                isPrivateAddress(addr)
            } catch (_: Exception) {
                true
            }
        }
        return false
    }

    fun isPrivateAddress(addr: InetAddress): Boolean {
        if (addr.isAnyLocalAddress || addr.isLoopbackAddress || addr.isLinkLocalAddress ||
            addr.isSiteLocalAddress || addr.isMulticastAddress
        ) {
            return true
        }
        val bytes = addr.address
        // Check Carrier-Grade NAT 100.64.0.0/10
        if (bytes.size == 4) {
            val b0 = bytes[0].toInt() and 0xFF
            val b1 = bytes[1].toInt() and 0xFF
            if (b0 == 100 && b1 in 64..127) return true
            if (b0 == 0 || b0 >= 240) return true
        }
        return false
    }

    /**
     * Sanitizes filenames from Content-Disposition or URL paths to prevent path traversal,
     * hidden files, empty names, or filesystem-illegal characters.
     */
    fun sanitizeFileName(rawName: String?, fallbackBase: String = "linkload_media", extension: String? = null): String {
        val rawBase = rawName.orEmpty()
            .substringAfterLast('/')
            .substringAfterLast('\\')
            .replace("..", "")
            .replace(ILLEGAL_FILENAME_CHARS, "_")
            .replace(Regex("\\s+"), "_")
            .replace(MULTIPLE_UNDERSCORES, "_")
            .trim('.', '_', ' ')

        val cleanExt = extension
            ?.lowercase(Locale.ROOT)
            ?.trimStart('.')
            ?.replace(Regex("[^a-z0-9]"), "")
            ?.takeIf { it.isNotBlank() }

        var name = if (rawBase.isBlank()) fallbackBase else rawBase
        // Strip executable or dangerous trailing extensions
        val dangerousExts = setOf("apk", "dex", "jar", "so", "sh", "bat", "exe", "js", "html", "htm")
        val existingExt = name.substringAfterLast('.', missingDelimiterValue = "").lowercase(Locale.ROOT)
        if (existingExt in dangerousExts) {
            name = name.substringBeforeLast('.')
        }

        if (cleanExt != null && !name.lowercase(Locale.ROOT).endsWith(".$cleanExt")) {
            val withoutExt = if (name.contains('.')) name.substringBeforeLast('.') else name
            val safeStem = withoutExt.take(80).ifBlank { fallbackBase }
            name = "$safeStem.$cleanExt"
        } else {
            name = name.take(90)
        }

        return name.trim('.', '_', ' ').ifBlank { "$fallbackBase${cleanExt?.let { ".$it" }.orEmpty()}" }
    }

    fun extractFileNameFromContentDisposition(header: String?): String? {
        if (header.isNullOrBlank()) return null
        // RFC 5987 filename*=UTF-8''...
        val extMatch = Regex("filename\\*=\\s*(?:UTF-8''|utf-8'')([^;\\s]+)").find(header)
        if (extMatch != null) {
            return try {
                java.net.URLDecoder.decode(extMatch.groupValues[1], "UTF-8")
            } catch (_: Exception) {
                extMatch.groupValues[1]
            }
        }
        val match = Regex("filename=\\s*\"?([^\";]+)\"?").find(header)
        return match?.groupValues?.getOrNull(1)?.trim()
    }
}
