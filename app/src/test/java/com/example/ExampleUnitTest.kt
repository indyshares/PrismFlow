package com.example

import com.example.data.model.FormatOption
import com.example.data.model.SourcePlatform
import org.junit.Assert.assertEquals
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun detectPlatformsCorrectly() {
        assertEquals(SourcePlatform.YOUTUBE, SourcePlatform.detect("https://www.youtube.com/watch?v=dQw4w9WgXcQ"))
        assertEquals(SourcePlatform.YOUTUBE_SHORTS, SourcePlatform.detect("https://youtube.com/shorts/abc123"))
        assertEquals(SourcePlatform.YOUTUBE_LIVE, SourcePlatform.detect("https://www.youtube.com/live/xyz789"))
        assertEquals(SourcePlatform.TIKTOK, SourcePlatform.detect("https://www.tiktok.com/@user/video/123456"))
        assertEquals(SourcePlatform.FACEBOOK, SourcePlatform.detect("https://www.facebook.com/reel/987654"))
        assertEquals(SourcePlatform.INSTAGRAM, SourcePlatform.detect("https://www.instagram.com/reel/C12345/"))
        assertEquals(SourcePlatform.GENERIC, SourcePlatform.detect("https://example.com/media/clip.mp4"))
    }

    @Test
    fun normalizeCodecsCorrectly() {
        assertEquals("H.264", FormatOption.normalizeCodecName("avc1.640028"))
        assertEquals("H.265", FormatOption.normalizeCodecName("hev1.1.6.L120.90"))
        assertEquals("VP9", FormatOption.normalizeCodecName("vp09.00.41.08"))
        assertEquals("AV1", FormatOption.normalizeCodecName("av01.0.08M.08"))
        assertEquals("AAC", FormatOption.normalizeCodecName("mp4a.40.2"))
        assertEquals("Opus", FormatOption.normalizeCodecName("opus"))
        assertEquals("FLAC", FormatOption.normalizeCodecName("flac"))
    }
}
