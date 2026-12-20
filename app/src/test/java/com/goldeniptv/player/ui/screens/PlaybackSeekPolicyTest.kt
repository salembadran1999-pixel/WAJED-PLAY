package com.goldeniptv.player.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Test

class PlaybackSeekPolicyTest {
    @Test fun clampsRewindAtStart() {
        assertEquals(0L, PlaybackSeekPolicy.relative(3_000L, -10_000L, 60_000L))
    }

    @Test fun clampsForwardAtEnd() {
        assertEquals(60_000L, PlaybackSeekPolicy.relative(59_000L, 10_000L, 60_000L))
    }

    @Test fun unknownDurationAllowsForwardSeek() {
        assertEquals(15_000L, PlaybackSeekPolicy.relative(5_000L, 10_000L, -1L))
    }

    @Test fun overflowDoesNotWrapPosition() {
        assertEquals(Long.MAX_VALUE, PlaybackSeekPolicy.relative(Long.MAX_VALUE - 2, 10L, -1L))
    }
}
