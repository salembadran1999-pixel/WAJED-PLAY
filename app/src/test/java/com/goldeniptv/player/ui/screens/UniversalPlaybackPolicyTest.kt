package com.goldeniptv.player.ui.screens

import org.junit.Assert.*
import org.junit.Test
import com.goldeniptv.player.data.m3u.M3uParser

class UniversalPlaybackPolicyTest {
    @Test fun supportedNetworkRoutes() {
        for (url in listOf("https://test.invalid/stream.m3u8", "rtsp://test.invalid/live"))
            assertTrue(UniversalPlaybackPolicy.allowed(url))
        for (scheme in listOf("rtmp", "rtmps", "udp", "rtp", "srt", "mms", "rtsps")) {
            assertTrue(UniversalPlaybackPolicy.altFirst("$scheme://test.invalid/live"))
            assertTrue(UniversalPlaybackPolicy.allowed("$scheme://test.invalid/live"))
        }
        for (url in listOf("file:///etc/hosts", "content://data", "javascript:alert(1)", ""))
            assertFalse(UniversalPlaybackPolicy.allowed(url))
    }
    @Test fun liveReconnectIsBounded() {
        assertEquals(1_000L, UniversalPlaybackPolicy.reconnectDelayMs(0))
        assertEquals(3_000L, UniversalPlaybackPolicy.reconnectDelayMs(1))
        assertNull(UniversalPlaybackPolicy.reconnectDelayMs(2))
        assertNull(UniversalPlaybackPolicy.reconnectDelayMs(100))
    }
    @Test fun transientHttpFailuresAreLimited() {
        for (code in listOf(408, 500, 502, 503, 504)) assertTrue(UniversalPlaybackPolicy.transientHttpStatus(code))
        for (code in listOf(400, 401, 403, 404, 410, 429)) assertFalse(UniversalPlaybackPolicy.transientHttpStatus(code))
    }
    @Test fun bufferProfilesAreValidAndLowRamIsBounded() {
        for (lowRam in listOf(false, true)) for (live in listOf(false, true)) {
            val p = UniversalPlaybackPolicy.bufferProfile(lowRam, live)
            assertTrue(p.start > 0 && p.start <= p.rebuffer)
            assertTrue(p.rebuffer <= p.min && p.min <= p.max)
            if (lowRam) assertTrue(p.targetBytes in 1..(64 * 1024 * 1024))
        }
        assertTrue(UniversalPlaybackPolicy.bufferProfile(false, false).max >
            UniversalPlaybackPolicy.bufferProfile(false, true).max)
        assertTrue(UniversalPlaybackPolicy.bufferProfile(false, false, 512).targetBytes >
            UniversalPlaybackPolicy.bufferProfile(false, false, 128).targetBytes)
        assertTrue(UniversalPlaybackPolicy.bufferProfile(false, false, 1024).targetBytes <= 192 * 1024 * 1024)
    }
    @Test fun actualExtensionOverridesStaleHint() {
        assertEquals("mkv", UniversalPlaybackPolicy.extension("https://test.invalid/a.MKV?token=0", "mp4"))
        assertEquals("m3u8", UniversalPlaybackPolicy.extension("https://test.invalid/a.m3u8#x", "ts"))
        assertEquals("mp4", UniversalPlaybackPolicy.extension("https://test.invalid/stream", ".MP4"))
    }
    @Test fun onlyFormatAndDecoderErrorsAreAutomatic() {
        for (code in listOf(3001, 3002, 3003, 3004, 4001, 4002, 4003, 4004, 4005))
            assertTrue(UniversalPlaybackPolicy.decoderOrContainerError(code))
        for (code in listOf(2001, 2002, 2004, 2005, 6001, 1000))
            assertFalse(UniversalPlaybackPolicy.decoderOrContainerError(code))
    }
    @Test fun playlistNetworkProtocols() {
        val playlist = "#EXTM3U\n#EXTINF:-1,RTMP\nrtmps://test.invalid/a\n#EXTINF:-1,UDP\nudp://@239.0.0.1:1234\n#EXTINF:-1,Local\nfile:///etc/hosts"
        assertEquals(listOf("RTMP", "UDP"), M3uParser.parse(playlist).map { it.title })
    }
}
