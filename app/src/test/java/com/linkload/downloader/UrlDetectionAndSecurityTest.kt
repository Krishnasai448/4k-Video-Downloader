package com.linkload.downloader

import com.linkload.downloader.domain.model.AnalysisStatus
import com.linkload.downloader.domain.model.PlatformType
import com.linkload.downloader.domain.usecase.AnalyzeLinkUseCase
import com.linkload.downloader.downloader.network.HttpClientFactory
import com.linkload.downloader.util.FormatUtils
import com.linkload.downloader.util.UrlSecurityValidator
import com.linkload.downloader.util.UrlValidationResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UrlDetectionAndSecurityTest {

    private val useCase = AnalyzeLinkUseCase(httpClient = HttpClientFactory.create())

    @Test
    fun `detects instagram reel, post, tv and story`() {
        val reel = useCase.classifyLocally("https://www.instagram.com/reel/ABC123/")
        assertEquals(PlatformType.INSTAGRAM, reel.platform)
        assertEquals("Reel", reel.metadata.contentSubtype)
        assertFalse(reel.canDownloadDirectly)
        assertTrue(reel.canImportOwnedMedia)

        val post = useCase.classifyLocally("https://instagram.com/p/XYZ789/")
        assertEquals(PlatformType.INSTAGRAM, post.platform)
        assertEquals("Post", post.metadata.contentSubtype)

        val story = useCase.classifyLocally("https://www.instagram.com/stories/user/12345/")
        assertEquals(AnalysisStatus.PRIVATE_OR_RESTRICTED, story.status)
    }

    @Test
    fun `detects facebook video, post and fb watch`() {
        val watch = useCase.classifyLocally("https://fb.watch/abcDEF123/")
        assertEquals(PlatformType.FACEBOOK, watch.platform)
        assertEquals("Watch Video", watch.metadata.contentSubtype)
        assertFalse(watch.canDownloadDirectly)

        val mobile = useCase.classifyLocally("https://m.facebook.com/user/videos/999/")
        assertEquals(PlatformType.FACEBOOK, mobile.platform)
        assertEquals("Video", mobile.metadata.contentSubtype)
    }

    @Test
    fun `detects x and legacy twitter post urls`() {
        val xUrl = useCase.classifyLocally("https://x.com/androiddev/status/123456789")
        assertEquals(PlatformType.X_TWITTER, xUrl.platform)
        assertEquals("Post", xUrl.metadata.contentSubtype)
        assertFalse(xUrl.canDownloadDirectly)

        val legacy = useCase.classifyLocally("https://www.twitter.com/kotlin/status/987654321")
        assertEquals(PlatformType.X_TWITTER, legacy.platform)
        assertEquals("Post", legacy.metadata.contentSubtype)
    }

    @Test
    fun `detects youtube watch, shorts and youtu be`() {
        val watch = useCase.classifyLocally("https://www.youtube.com/watch?v=dQw4w9WgXcQ")
        assertEquals(PlatformType.YOUTUBE, watch.platform)
        assertEquals("Video", watch.metadata.contentSubtype)
        assertFalse(watch.canDownloadDirectly)
        assertEquals(AnalysisStatus.PLATFORM_OFFICIAL_DOWNLOAD_REQUIRED, watch.status)

        val shorts = useCase.classifyLocally("https://youtube.com/shorts/abcd1234")
        assertEquals(PlatformType.YOUTUBE, shorts.platform)
        assertEquals("Shorts", shorts.metadata.contentSubtype)

        val shortHost = useCase.classifyLocally("https://youtu.be/abcd1234")
        assertEquals(PlatformType.YOUTUBE, shortHost.platform)
        assertEquals("Video", shortHost.metadata.contentSubtype)
    }

    @Test
    fun `detects direct media urls`() {
        val mp4 = useCase.classifyLocally("https://cdn.example.org/videos/clip.mp4")
        assertEquals(PlatformType.DIRECT_MEDIA, mp4.platform)
        assertEquals(AnalysisStatus.DIRECT_MEDIA_DOWNLOADABLE, mp4.status)

        val img = useCase.classifyLocally("https://cdn.example.org/photos/banner.webp")
        assertEquals(PlatformType.DIRECT_MEDIA, img.platform)
    }

    @Test
    fun `rejects invalid and malicious schemes and private ssrf targets`() {
        val fileScheme = UrlSecurityValidator.validate("file:///etc/passwd")
        assertTrue(fileScheme is UrlValidationResult.Invalid)
        assertTrue((fileScheme as UrlValidationResult.Invalid).isUnsupportedScheme)

        val jsScheme = UrlSecurityValidator.validate("javascript:alert(1)")
        assertTrue(jsScheme is UrlValidationResult.Invalid)

        val localhost = UrlSecurityValidator.validate("http://127.0.0.1:8080/video.mp4")
        assertTrue(localhost is UrlValidationResult.Invalid)

        val metadataIp = UrlSecurityValidator.validate("http://169.254.169.254/latest/meta-data/")
        assertTrue(metadataIp is UrlValidationResult.Invalid)

        val privateLan = UrlSecurityValidator.validate("http://192.168.1.10/movie.mp4")
        assertTrue(privateLan is UrlValidationResult.Invalid)

        val embeddedCreds = UrlSecurityValidator.validate("https://user:pass@example.org/video.mp4")
        assertTrue(embeddedCreds is UrlValidationResult.Invalid)

        val empty = UrlSecurityValidator.validate("   ")
        assertTrue(empty is UrlValidationResult.Invalid)
    }

    @Test
    fun `sanitizes path traversal and dangerous extensions from filenames`() {
        val traversed = UrlSecurityValidator.sanitizeFileName("../../evil/clip:test?.mp4", extension = "mp4")
        assertFalse(traversed.contains(".."))
        assertFalse(traversed.contains("/"))
        assertFalse(traversed.contains(":"))
        assertTrue(traversed.endsWith(".mp4"))

        val apk = UrlSecurityValidator.sanitizeFileName("payload.apk", extension = "mp4")
        assertTrue(apk.endsWith(".mp4"))
        assertFalse(apk.contains(".apk"))
    }

    @Test
    fun `extracts multiple urls safely from shared text`() {
        val shared = "Check this out https://youtu.be/abc123 and also https://cdn.example.org/demo.mp4."
        val urls = FormatUtils.extractUrlsFromText(shared)
        assertEquals(listOf("https://youtu.be/abc123", "https://cdn.example.org/demo.mp4"), urls)
    }
}
