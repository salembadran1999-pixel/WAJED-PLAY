package com.goldeniptv.player.ui.screens

import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request
import org.junit.Assert.*
import org.junit.Test

class PlaybackRedirectPolicyTest {
    private val source = "http://provider.example:80/live/u/p/123.ts?token=old".toHttpUrl()
    private val request = Request.Builder().url(source)
        .header("Authorization", "Bearer fixture").header("Cookie", "session=fixture")
        .header("Proxy-Authorization", "fixture").header("Referer", source.toString())
        .header("Host", "provider.example").header("Origin", "http://provider.example")
        .header("Range", "bytes=123-").header("User-Agent", "WAJED-PLAY BY SALEM BADRAN").build()

    @Test fun relativeAndSecureUpgrade() {
        assertEquals("http://provider.example/live/u/p/segment.ts", PlaybackRedirectPolicy.resolve(source, "segment.ts").toString())
        assertEquals("https://provider.example/file.ts", PlaybackRedirectPolicy.resolve(source, "https://provider.example/file.ts").toString())
    }
    @Test fun providerRedirectToCdnOrPortPreservesRangeButNotSecrets() {
        for (location in listOf("https://cdn.example:8443/signed.ts?ticket=issued", "http://provider.example:8080/file.mp4", "//cdn.example/file.m3u8")) {
            val next = PlaybackRedirectPolicy.next(request, location, 302, 1)
            assertEquals(source.resolve(location), next.url)
            assertEquals("bytes=123-", next.header("Range"))
            assertEquals("WAJED-PLAY BY SALEM BADRAN", next.header("User-Agent"))
            for (header in listOf("Authorization", "Cookie", "Proxy-Authorization", "Referer", "Host", "Origin")) assertNull(next.header(header))
            assertNull(next.url.queryParameter("token"))
        }
    }
    @Test fun sameOriginKeepsHeaders() {
        val next = PlaybackRedirectPolicy.next(request, "/segment.ts", 307, 1)
        assertEquals(request.header("Authorization"), next.header("Authorization"))
        assertEquals(request.header("Range"), next.header("Range"))
    }
    @Test fun rejectsDowngradeAndUnsafeUrls() {
        assertNull(PlaybackRedirectPolicy.resolve("https://provider.example/live.ts".toHttpUrl(), "http://cdn.example/live.ts"))
        for (location in listOf("http://u:p@cdn.example/file.ts", "/file.ts#fragment", "file:///tmp/video", "", "http://cdn.example/\\bad")) {
            assertNull(PlaybackRedirectPolicy.resolve(source, location))
        }
    }
    @Test fun boundedHopsAndMissingLocation() {
        assertEquals("GET", PlaybackRedirectPolicy.next(request, "/a", 303, 5).method)
        assertEquals("HEAD", PlaybackRedirectPolicy.next(request.newBuilder().head().build(), "/a", 303, 1).method)
        assertThrows(MediaRedirectException::class.java) { PlaybackRedirectPolicy.next(request, "/a", 302, 6) }
        assertThrows(MediaRedirectException::class.java) { PlaybackRedirectPolicy.next(request, null, 302, 1) }
        assertThrows(MediaRedirectException::class.java) { PlaybackRedirectPolicy.next(request, "/a", 403, 1) }
    }
}
