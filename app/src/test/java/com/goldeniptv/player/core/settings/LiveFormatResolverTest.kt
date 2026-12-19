package com.goldeniptv.player.core.settings

import com.goldeniptv.player.data.model.MediaItem
import com.goldeniptv.player.data.model.MediaKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class LiveFormatResolverTest {
    private val source = "https://example.invalid/panel|demo"
    private val live = MediaItem(
        id = "42", title = "Test channel", kind = MediaKind.LIVE,
        streamUrl = "https://example.invalid/panel/live/demo/fake-password/42.ts",
        sourceKey = source, extension = "ts"
    )

    @Test fun switchesOnlyXtreamLiveSuffixAndExtension() {
        val hls = resolveLiveFormat(live, LiveFormat.HLS)
        assertEquals("https://example.invalid/panel/live/demo/fake-password/42.m3u8", hls.streamUrl)
        assertEquals("m3u8", hls.extension)
        assertEquals(live, resolveLiveFormat(hls, LiveFormat.TS))
    }

    @Test fun leavesProviderDefaultUntouched() {
        assertSame(live, resolveLiveFormat(live, LiveFormat.SOURCE))
    }

    @Test fun doesNotRewriteM3uOrOtherMediaKinds() {
        val playlist = live.copy(sourceKey = "https://example.invalid/playlist.m3u")
        val movie = live.copy(kind = MediaKind.MOVIE)
        assertSame(playlist, resolveLiveFormat(playlist, LiveFormat.HLS))
        assertSame(movie, resolveLiveFormat(movie, LiveFormat.HLS))
    }

    @Test fun mismatchedHostUsernameOrStreamIdAreNotRewritten() {
        for (invalid in listOf(
            live.copy(streamUrl = live.streamUrl.replace("example.invalid", "other.invalid")),
            live.copy(streamUrl = live.streamUrl.replace("/demo/", "/other/")),
            live.copy(streamUrl = live.streamUrl.replace("42.ts", "99.ts"))
        )) assertSame(invalid, resolveLiveFormat(invalid, LiveFormat.HLS))
    }

    @Test fun retainsEncodedCredentialsAndQuery() {
        val encoded = live.copy(streamUrl = "https://example.invalid/panel/live/demo/a%20b/42.ts?token=sample")
        assertEquals("https://example.invalid/panel/live/demo/a%20b/42.m3u8?token=sample",
            resolveLiveFormat(encoded, LiveFormat.HLS).streamUrl)
    }
}
