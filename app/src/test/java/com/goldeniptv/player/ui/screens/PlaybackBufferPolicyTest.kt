package com.goldeniptv.player.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Test

class PlaybackBufferPolicyTest {
    @Test fun unknownAndInvalidDurationsDoNotShowProgress() {
        assertEquals(0f, PlaybackBufferPolicy.fraction(9_000L, 0L), 0f)
        assertEquals(0f, PlaybackBufferPolicy.fraction(9_000L, -1L), 0f)
    }
    @Test fun realBufferFractionIsClamped() {
        assertEquals(0.4f, PlaybackBufferPolicy.fraction(40L, 100L), 0.0001f)
        assertEquals(0f, PlaybackBufferPolicy.fraction(-1L, 100L), 0f)
        assertEquals(1f, PlaybackBufferPolicy.fraction(101L, 100L), 0f)
    }
}
