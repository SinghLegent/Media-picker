package com.example

import com.example.domain.model.PlatformType
import com.example.domain.platform.PlatformDetector
import com.example.ui.util.Formatters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun `platform detector accurately classifies all 15 supported platforms`() {
        assertEquals(PlatformType.YOUTUBE, PlatformDetector.detectPlatform("https://www.youtube.com/watch?v=dQw4w9WgXcQ"))
        assertEquals(PlatformType.YOUTUBE, PlatformDetector.detectPlatform("https://youtu.be/dQw4w9WgXcQ"))
        assertEquals(PlatformType.YOUTUBE_SHORTS, PlatformDetector.detectPlatform("https://www.youtube.com/shorts/abc123"))
        assertEquals(PlatformType.INSTAGRAM, PlatformDetector.detectPlatform("https://www.instagram.com/p/Cxyz123/"))
        assertEquals(PlatformType.INSTAGRAM_REELS, PlatformDetector.detectPlatform("https://www.instagram.com/reel/Cxyz123/"))
        assertEquals(PlatformType.INSTAGRAM_STORIES, PlatformDetector.detectPlatform("https://www.instagram.com/stories/user/12345/"))
        assertEquals(PlatformType.TIKTOK, PlatformDetector.detectPlatform("https://www.tiktok.com/@creator/video/12345"))
        assertEquals(PlatformType.SNAPCHAT, PlatformDetector.detectPlatform("https://www.snapchat.com/spotlight/abc123"))
        assertEquals(PlatformType.FACEBOOK, PlatformDetector.detectPlatform("https://www.facebook.com/watch/?v=12345"))
        assertEquals(PlatformType.FACEBOOK_REELS, PlatformDetector.detectPlatform("https://www.facebook.com/reel/12345"))
        assertEquals(PlatformType.X_TWITTER, PlatformDetector.detectPlatform("https://x.com/user/status/12345"))
        assertEquals(PlatformType.REDDIT, PlatformDetector.detectPlatform("https://www.reddit.com/r/pics/comments/abc/title/"))
        assertEquals(PlatformType.PINTEREST, PlatformDetector.detectPlatform("https://www.pinterest.com/pin/12345/"))
        assertEquals(PlatformType.VIMEO, PlatformDetector.detectPlatform("https://vimeo.com/12345678"))
        assertEquals(PlatformType.DAILYMOTION, PlatformDetector.detectPlatform("https://www.dailymotion.com/video/x8abcde"))
        assertEquals(PlatformType.DIRECT_MEDIA, PlatformDetector.detectPlatform("https://cdn.example.com/sample.mp4"))
        assertEquals(PlatformType.DIRECT_MEDIA, PlatformDetector.detectPlatform("https://cdn.example.com/song.mp3"))
        assertEquals(PlatformType.DIRECT_MEDIA, PlatformDetector.detectPlatform("https://cdn.example.com/photo.png"))
    }

    @Test
    fun `url normalizer rejects malformed or blank inputs and adds https when missing`() {
        assertNull(PlatformDetector.normalizeAndValidateUrl(""))
        assertNull(PlatformDetector.normalizeAndValidateUrl("not a valid url"))
        assertNull(PlatformDetector.normalizeAndValidateUrl("ftp://example.com/file.mp4"))
        assertNotNull(PlatformDetector.normalizeAndValidateUrl("example.com/video.mp4"))
        assertEquals(
            "https://example.com/video.mp4",
            PlatformDetector.normalizeAndValidateUrl("example.com/video.mp4")
        )
    }

    @Test
    fun `every showcased platform provides an official guide`() {
        PlatformDetector.supportedShowcasePlatforms.forEach { platform ->
            val guide = PlatformDetector.getPlatformGuide(platform)
            assertTrue(guide.officialSteps.isNotEmpty())
            assertTrue(guide.summary.isNotBlank())
        }
    }

    @Test
    fun `formatters produce accurate size and duration labels`() {
        assertEquals("512 B", Formatters.formatBytes(512))
        assertEquals("1.5 KB", Formatters.formatBytes(1536))
        assertEquals("2.0 MB", Formatters.formatBytes(2L * 1024L * 1024L))
        assertEquals("01:05", Formatters.formatDuration(65_000L))
        assertEquals("1:01:05", Formatters.formatDuration(3_665_000L))
        assertEquals("—", Formatters.formatDuration(null))
    }
}
