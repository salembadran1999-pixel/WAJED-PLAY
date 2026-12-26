package com.goldeniptv.player.ui.screens

import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.*
import org.junit.Test

class PlaybackRedirectPolicyTest {
    private val source = "http://orien.live:80/live/u/p/123.ts".toHttpUrl()

    @Test fun sameOriginRelativeRedirectAllowed() {
        assertEquals("http://orien.live/live/u/p/segment.ts",
            PlaybackRedirectPolicy.resolve(source, "/live/u/p/segment.ts")?.toString())
    }

    @Test fun sameHostHttpsUpgradeAllowed() {
        assertEquals("https://orien.live/live/u/p/123.ts",
            PlaybackRedirectPolicy.resolve(source, "https://orien.live/live/u/p/123.ts")?.toString())
    }

    @Test fun crossHostRedirectRejected() {
        assertNull(PlaybackRedirectPolicy.resolve(source, "https://cdn.example/stream.ts"))
    }

    @Test fun downgradeRejected() {
        assertNull(PlaybackRedirectPolicy.resolve("https://orien.live/live/u/p/123.ts".toHttpUrl(),
            "http://orien.live/live/u/p/123.ts"))
    }

    @Test fun unapprovedPortChangeRejected() {
        assertNull(PlaybackRedirectPolicy.resolve(source, "https://orien.live:8443/live/u/p/123.ts"))
    }

    @Test fun userInfoAndFragmentsRejected() {
        assertNull(PlaybackRedirectPolicy.resolve(source, "http://user:pass@orien.live/stream.ts"))
        assertNull(PlaybackRedirectPolicy.resolve(source, "/stream.ts#fragment"))
    }
}
