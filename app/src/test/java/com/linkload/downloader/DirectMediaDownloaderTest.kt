package com.linkload.downloader

import com.linkload.downloader.domain.model.MediaType
import com.linkload.downloader.downloader.engine.DirectMediaDownloader
import com.linkload.downloader.downloader.engine.DownloadEngineResult
import com.linkload.downloader.downloader.network.HttpClientFactory
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicBoolean

class DirectMediaDownloaderTest {

    private lateinit var server: MockWebServer
    private lateinit var tempDir: File

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        tempDir = java.nio.file.Files.createTempDirectory("linkload_dl_test").toFile()
    }

    @After
    fun tearDown() {
        server.shutdown()
        tempDir.deleteRecursively()
    }

    private fun downloader(freeSpace: (Long) -> Boolean = { true }) = DirectMediaDownloader(
        httpClient = HttpClientFactory.create(connectTimeoutSeconds = 5, readTimeoutSeconds = 5),
        allowPrivateHostsForTesting = true,
        freeSpaceChecker = freeSpace,
    )

    @Test
    fun `downloads direct mp4 successfully and verifies sha256`() {
        val payload = ByteArray(16 * 1024) { (it % 251).toByte() }
        val expectedSha = MessageDigest.getInstance("SHA-256").digest(payload).joinToString("") { "%02x".format(it) }
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "video/mp4")
                .setHeader("Accept-Ranges", "bytes")
                .setHeader("Content-Disposition", "attachment; filename=\"sample_clip.mp4\"")
                .setBody(Buffer().write(payload)),
        )

        val dest = File(tempDir, "out.part")
        val result = downloader().download(server.url("/sample_clip.mp4").toString(), dest)

        assertTrue(result is DownloadEngineResult.Success)
        val success = result as DownloadEngineResult.Success
        assertEquals(payload.size.toLong(), success.totalBytes)
        assertEquals(MediaType.VIDEO, success.mediaType)
        assertEquals("sample_clip.mp4", success.resolvedFileName)
        assertEquals(expectedSha, success.checksumSha256)
        assertTrue(success.supportsRange)
    }

    @Test
    fun `follows validated 302 redirect`() {
        val payload = "PNGDATA12345678".toByteArray()
        server.enqueue(
            MockResponse()
                .setResponseCode(302)
                .setHeader("Location", server.url("/final/photo.png").toString()),
        )
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "image/png")
                .setBody(Buffer().write(payload)),
        )

        val dest = File(tempDir, "redirect.part")
        val result = downloader().download(server.url("/old/photo.png").toString(), dest)
        assertTrue(result is DownloadEngineResult.Success)
        assertEquals(MediaType.IMAGE, (result as DownloadEngineResult.Success).mediaType)
    }

    @Test
    fun `resumes partial file using HTTP 206 byte range`() {
        val fullPayload = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ".toByteArray()
        val partialBytes = 10
        val dest = File(tempDir, "resume.part")
        dest.writeBytes(fullPayload.copyOfRange(0, partialBytes))

        val remainder = fullPayload.copyOfRange(partialBytes, fullPayload.size)
        server.enqueue(
            MockResponse()
                .setResponseCode(206)
                .setHeader("Content-Type", "audio/mpeg")
                .setHeader("Content-Range", "bytes $partialBytes-${fullPayload.size - 1}/${fullPayload.size}")
                .setHeader("Content-Length", remainder.size.toString())
                .setBody(Buffer().write(remainder)),
        )

        val result = downloader().download(server.url("/track.mp3").toString(), dest)
        val req = server.takeRequest()
        assertEquals("bytes=$partialBytes-", req.getHeader("Range"))
        assertTrue(result is DownloadEngineResult.Success)
        assertEquals(fullPayload.size.toLong(), dest.length())
        assertEquals(String(fullPayload), String(dest.readBytes()))
    }

    @Test
    fun `handles 403 404 429 and 500 responses accurately`() {
        val cases = listOf(
            403 to false,
            404 to false,
            429 to true,
            500 to true,
        )
        cases.forEach { (code, expectedRetryable) ->
            server.enqueue(MockResponse().setResponseCode(code))
            val result = downloader().download(server.url("/err_$code.mp4").toString(), File(tempDir, "err_$code.part"))
            assertTrue("Expected Error for HTTP $code", result is DownloadEngineResult.Error)
            val err = result as DownloadEngineResult.Error
            assertEquals(code, err.httpCode)
            assertEquals(expectedRetryable, err.isRetryable)
        }
    }

    @Test
    fun `rejects html content type disguised as mp4`() {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "text/html; charset=utf-8")
                .setBody("<html>Not a video</html>"),
        )
        val result = downloader().download(server.url("/fake.mp4").toString(), File(tempDir, "fake.part"))
        assertTrue(result is DownloadEngineResult.Error)
        assertFalse((result as DownloadEngineResult.Error).isRetryable)
    }

    @Test
    fun `detects truncated content length mismatch`() {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "video/mp4")
                .setBody("short")
                .setHeader("Content-Length", "1000"),
        )
        val result = downloader().download(server.url("/short.mp4").toString(), File(tempDir, "short.part"))
        assertTrue(result is DownloadEngineResult.Error)
        assertTrue((result as DownloadEngineResult.Error).isRetryable)
    }

    @Test
    fun `handles insufficient storage cleanly`() {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "video/mp4")
                .setHeader("Content-Length", "5000000")
                .setBody("data"),
        )
        val result = downloader(freeSpace = { false }).download(
            server.url("/big.mp4").toString(),
            File(tempDir, "big.part"),
        )
        assertTrue(result is DownloadEngineResult.Error)
        assertTrue((result as DownloadEngineResult.Error).message.contains("storage", ignoreCase = true))
    }

    @Test
    fun `cancels cleanly and removes partial file`() {
        val dest = File(tempDir, "cancel.part")
        val cancelFlag = AtomicBoolean(true)
        val result = downloader().download(
            sourceUrl = server.url("/clip.mp4").toString(),
            destinationFile = dest,
            cancelFlag = cancelFlag,
        )
        assertTrue(result is DownloadEngineResult.Cancelled)
        assertFalse(dest.exists())
    }
}
