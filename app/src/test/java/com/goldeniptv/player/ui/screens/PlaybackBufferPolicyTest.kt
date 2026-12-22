package com.goldeniptv.player.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Test

class PlaybackBufferPolicyTest {
    @Test fun unknownAndInvalidDurationsDoNotShowProgress() {
        assertEquals(0f, PlaybackBufferPolicy.fraction(9_000L, 0L), 0f)
        assertEquals(0f, PlaybackBufferPolicy.fraction(9_000L, -1L), 0f)
    }
    @Test fun resizeCycleUsesAllFourModes() {
        assertEquals("FILL", PlaybackBufferPolicy.nextResize("FIT"))
        assertEquals("ZOOM", PlaybackBufferPolicy.nextResize("FILL"))
        assertEquals("ORIGINAL", PlaybackBufferPolicy.nextResize("ZOOM"))
        assertEquals("FIT", PlaybackBufferPolicy.nextResize("ORIGINAL"))
    }
    @Test fun endpointRejectsOneSmallDipButAcceptsRealLossAndSeek() {
        val filter = BufferedEndpointFilter()
        assertEquals(30_000L, filter.sample(10_000L, 30_000L, 90_000L))
        assertEquals(30_000L, filter.sample(10_500L, 29_000L, 90_000L))
        assertEquals(29_000L, filter.sample(11_000L, 29_000L, 90_000L))
        assertEquals(15_000L, filter.sample(12_000L, 15_000L, 90_000L))
        filter.reset(60_000L)
        assertEquals(62_000L, filter.sample(60_000L, 62_000L, 90_000L))
    }
    @Test fun realBufferFractionIsClamped() {
        assertEquals(0.4f, PlaybackBufferPolicy.fraction(40L, 100L), 0.0001f)
        assertEquals(0f, PlaybackBufferPolicy.fraction(-1L, 100L), 0f)
        assertEquals(1f, PlaybackBufferPolicy.fraction(101L, 100L), 0f)
    }
}
