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
    fun restoresEpisodeWithExactParentAndAccount() {
        val series = MediaItem("42", "Series", MediaKind.SERIES, sourceKey = "account")
        val episode = MediaItem("8", "Episode 8", MediaKind.EPISODE, sourceKey = "account", parentSeriesId = "42")
        org.junit.Assert.assertEquals(series, resumeParentSeries(episode, listOf(series, series.copy(sourceKey = "other"))))
        org.junit.Assert.assertNull(resumeParentSeries(episode, listOf(series.copy(sourceKey = "other"))))
    }

    @Test
    fun legacyEpisodeRejectsAmbiguousParent() {
        val series = MediaItem("42", "Series", MediaKind.SERIES, sourceKey = "account")
        val episode = MediaItem("8", "Series - S01E08", MediaKind.EPISODE, sourceKey = "account")
        org.junit.Assert.assertEquals(series, resumeParentSeries(episode, listOf(series)))
        org.junit.Assert.assertNull(resumeParentSeries(episode, listOf(series, series.copy(id = "43"))))
    }
}
