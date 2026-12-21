package com.goldeniptv.player.data.model

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class ContentRequestSearchTest {
    private val movie = MediaItem("1", "الأبطال", MediaKind.MOVIE)
    private val series = MediaItem("2", "الأبطال", MediaKind.SERIES)
    private val english = MediaItem("3", "Spider-Man: Homecoming", MediaKind.MOVIE)
    private val sequel = MediaItem("4", "الأبطال 2", MediaKind.MOVIE)
    private val titleWithYear = MediaItem("5", "الأبطال (2025)", MediaKind.MOVIE)
    private val catalogue = listOf(movie, series, english, sequel, titleWithYear)

    @Test fun exactArabicAndTypeMatching() = runBlocking {
        assertEquals(listOf(movie), ContentRequestSearch.find(catalogue, "  الاَبطال ", MediaKind.MOVIE))
        assertEquals(listOf(series), ContentRequestSearch.find(catalogue, "الابطال", MediaKind.SERIES))
        assertEquals(listOf(sequel), ContentRequestSearch.find(catalogue, "الأبطال 2", MediaKind.MOVIE))
        assertEquals(listOf(titleWithYear), ContentRequestSearch.find(catalogue, "الأبطال (2025)", MediaKind.MOVIE))
    }

    @Test fun noPartialOrSimilarTitles() = runBlocking {
        assertTrue(ContentRequestSearch.find(catalogue, "بطل", MediaKind.MOVIE).isEmpty())
        assertTrue(ContentRequestSearch.find(catalogue, "Spider-Man", MediaKind.MOVIE).isEmpty())
        assertTrue(ContentRequestSearch.find(catalogue, "Spider Man Homecoming", MediaKind.MOVIE).isEmpty())
        assertEquals(listOf(english), ContentRequestSearch.find(catalogue, " SPIDER-MAN:   HOMECOMING ", MediaKind.MOVIE))
        assertTrue(ContentRequestSearch.find(catalogue, "غير موجود", MediaKind.MOVIE).isEmpty())
        assertFalse(ContentRequestSearch.validTitle("!!"))
    }
}
