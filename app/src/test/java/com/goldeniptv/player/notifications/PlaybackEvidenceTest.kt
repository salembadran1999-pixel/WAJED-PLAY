package com.goldeniptv.player.notifications

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackEvidenceTest {
    @Test fun neverReportsWithoutRenderedFrame() {
        val proof = PlaybackEvidence()
        for (i in 0..20) assertFalse(proof.sample(i * 1_000L, true, i * 1_000L))
    }

    @Test fun reportsOnlyAfterFiveSecondsOfProgressAndLimitsRepeat() {
        val proof = PlaybackEvidence()
        proof.renderedFrame()
        for (i in 0..4) assertFalse(proof.sample(i * 1_000L, true, i * 1_000L))
        assertTrue(proof.sample(5_000L, true, 5_000L))
        for (i in 6..19) assertFalse(proof.sample(i * 1_000L, true, i * 1_000L))
        assertTrue(proof.sample(20_000L, true, 20_000L))
    }

    @Test fun pauseAndSeekCannotSupplyProof() {
        val proof = PlaybackEvidence()
        proof.renderedFrame()
        for (i in 0..10) assertFalse(proof.sample(i * 1_000L, false, i * 1_000L))
        assertFalse(proof.sample(11_000L, true, 100_000L))
        for (i in 1..4) assertFalse(proof.sample(11_000L + i * 1_000L, true, 100_000L + i * 1_000L))
        assertTrue(proof.sample(16_000L, true, 105_000L))
        proof.reset()
        for (i in 17..40) assertFalse(proof.sample(i * 1_000L, true, i * 1_000L))
    }
}
