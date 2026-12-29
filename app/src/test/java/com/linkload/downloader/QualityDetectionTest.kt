package com.linkload.downloader

import com.linkload.downloader.util.FormatUtils
import com.linkload.downloader.util.MediaTypeResolver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QualityDetectionTest {

    @Test
    fun `2160p source advertises 4K with no downgrade warning`() {
        val (options, note) = MediaTypeResolver.buildHonestQualityOptions(
            downloadUrl = "https://cdn.example.org/4k.mp4",
            mimeType = "video/mp4",
            container = "MP4",
            codec = "HEVC",
            fileSizeBytes = 120_000_000L,
            width = 3840,
            height = 2160,
            isAudioOnly = false,
        )
        assertEquals(1, options.size)
        assertTrue(options.first().label.contains("4K"))
        assertNull(note)
        assertEquals("4K (3840×2160)", FormatUtils.formatResolution(3840, 2160))
    }

    @Test
    fun `1080p source explicitly states 4K is unavailable`() {
        val (options, note) = MediaTypeResolver.buildHonestQualityOptions(
            downloadUrl = "https://cdn.example.org/1080p.mp4",
            mimeType = "video/mp4",
            container = "MP4",
            codec = null,
            fileSizeBytes = 40_000_000L,
            width = 1920,
            height = 1080,
            isAudioOnly = false,
        )
        assertEquals(1, options.size)
        assertFalse(options.first().label.contains("4K"))
        assertTrue(options.first().label.contains("1080p"))
        assertNotNull(note)
        assertTrue(note!!.contains("4K is not available"))
        assertTrue(note.contains("1080p"))
    }

    @Test
    fun `1440p and 720p sources map accurately`() {
        assertEquals("2K (2560×1440)", FormatUtils.formatResolution(2560, 1440))
        assertEquals("720p (1280×720)", FormatUtils.formatResolution(1280, 720))
        assertNull(FormatUtils.formatResolution(0, 0))
        assertNull(FormatUtils.formatResolution(null, 1080))
    }

    @Test
    fun `unknown resolution does not fabricate quality tiers`() {
        val (options, note) = MediaTypeResolver.buildHonestQualityOptions(
            downloadUrl = "https://cdn.example.org/raw.mp4",
            mimeType = "video/mp4",
            container = "MP4",
            codec = null,
            fileSizeBytes = null,
            width = null,
            height = null,
            isAudioOnly = false,
        )
        assertEquals(1, options.size)
        assertFalse(options.first().label.contains("4K"))
        assertFalse(options.first().label.contains("1080p"))
        assertTrue(note!!.contains("not exposed"))
    }

    @Test
    fun `audio only source returns audio label`() {
        val (options, _) = MediaTypeResolver.buildHonestQualityOptions(
            downloadUrl = "https://cdn.example.org/song.mp3",
            mimeType = "audio/mpeg",
            container = "MP3",
            codec = null,
            fileSizeBytes = 5_000_000L,
            width = null,
            height = null,
            isAudioOnly = true,
        )
        assertTrue(options.first().isAudioOnly)
        assertEquals("Original Audio", options.first().label)
    }
}
