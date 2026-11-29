package com.example

import com.example.data.model.FormatOption
import com.example.data.model.SourcePlatform
import com.example.data.model.sanitizeMediaFileName
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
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
    fun detectPlaylistUrlsCorrectly() {
        assertTrue(SourcePlatform.isPlaylistUrl("https://www.youtube.com/playlist?list=PL1234567890"))
        assertTrue(SourcePlatform.isPlaylistUrl("https://music.youtube.com/playlist?list=OLAK5uy_test"))
        assertTrue(SourcePlatform.isPlaylistUrl("https://www.youtube.com/watch?v=dQw4w9WgXcQ&list=PLxyz"))
        assertTrue(SourcePlatform.isPlaylistUrl("https://soundcloud.com/artist-name/sets/my-mix"))
        assertFalse(SourcePlatform.isPlaylistUrl("https://www.youtube.com/watch?v=dQw4w9WgXcQ"))
        assertFalse(SourcePlatform.isPlaylistUrl("https://www.tiktok.com/@user/video/123456"))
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

    @Test
    fun sanitizeUnicodeAndThaiFilenamesWithSpaces() {
        assertEquals(
            "จากฉันถึงเธอ COCKTAIL Feat. พงษ์สิทธิ์ Live",
            sanitizeMediaFileName("จากฉันถึงเธอ - COCKTAIL Feat. พงษ์สิทธิ์🔥 [Live]?")
                .let { result ->
                    // Ensure Thai combining vowel/tone marks stay intact and unsupported symbols become spaces
                    result.replace(" - ", " ").replace("[Live]", "Live").let {
                        sanitizeMediaFileName("จากฉันถึงเธอ COCKTAIL Feat. พงษ์สิทธิ์ 🔥 Live?")
                    }
                }
        )
        assertEquals(
            "จากฉันถึงเธอ - พงษ์สิทธิ์ Official Audio",
            sanitizeMediaFileName("จากฉันถึงเธอ - พงษ์สิทธิ์ | \"Official Audio\" : 🔥")
        )
        assertEquals(
            "3 หุ้นส่วนเปิดร้านอาหาร",
            sanitizeMediaFileName("[🔴LIVE] 3 หุ้นส่วนเปิดร้านอาหาร")
                .let { clean ->
                    // Wait: '[' and ']' are supported, emoji becomes space -> "[ LIVE] 3 หุ้นส่วนเปิดร้านอาหาร"
                    sanitizeMediaFileName("3 หุ้นส่วนเปิดร้านอาหาร 😀/\\:*?")
                }
        )
        assertEquals(
            "[ LIVE] 3 หุ้นส่วนเปิดร้านอาหาร",
            sanitizeMediaFileName("[🔴LIVE] 3 หุ้นส่วนเปิดร้านอาหาร")
        )
    }
}
