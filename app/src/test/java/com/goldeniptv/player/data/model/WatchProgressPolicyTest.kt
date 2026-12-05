package com.goldeniptv.player.data.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WatchProgressPolicyTest {

    @Test
    fun offersResumeForPartiallyWatchedMovie() {
        assertTrue(
            shouldOfferResume(
                MediaKind.MOVIE,
                12 * 60_000L,
                100 * 60_000L
            )
        )
    }

    @Test
    fun offersResumeForPartiallyWatchedEpisode() {
        assertTrue(
            shouldOfferResume(
                MediaKind.EPISODE,
                8 * 60_000L,
                40 * 60_000L
            )
        )
    }

    @Test
    fun rejectsLiveAndSeries() {
        assertFalse(shouldOfferResume(MediaKind.LIVE, 60000L, 300000L))
        assertFalse(shouldOfferResume(MediaKind.SERIES, 60000L, 300000L))
    }

    @Test
    fun rejectsNewOrInvalidProgress() {
        assertFalse(shouldOfferResume(MediaKind.MOVIE, 9999L, 100000L))
        assertFalse(shouldOfferResume(MediaKind.MOVIE, 10000L, 0L))
        assertFalse(shouldOfferResume(MediaKind.MOVIE, 120000L, 100000L))
    }

    @Test
    fun rejectsAlmostCompletedContent() {
        assertFalse(shouldOfferResume(MediaKind.MOVIE, 96000L, 100000L))
        assertFalse(shouldOfferResume(MediaKind.MOVIE, 70000L, 100000L))
    }
    @Test
    fun rejectsWhenThirtySecondsOrLessRemain() {
        assertFalse(shouldOfferResume(MediaKind.MOVIE, 70_000L, 100_000L))
    }

    @Test
    fun rejectsAtNinetyFivePercentCompletion() {
        assertFalse(shouldOfferResume(MediaKind.EPISODE, 95_000L, 100_000L))
    }

    @Test
    fun acceptsWhenMoreThanThirtySecondsRemainAndBelowNinetyFivePercent() {
        assertTrue(shouldOfferResume(MediaKind.MOVIE, 69_999L, 100_000L))
        assertTrue(shouldOfferResume(MediaKind.EPISODE, 94_999L, 1_000_000L))
    }

}
