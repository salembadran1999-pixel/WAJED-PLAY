package com.goldeniptv.player.data.model

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class ContentRequestSearchTest {
    private val movie = MediaItem("1", "فيلم الأبطال (2025)", MediaKind.MOVIE)
    private val series = MediaItem("2", "الأبطال", MediaKind.SERIES)
    private val english = MediaItem("3", "Spider-Man: Homecoming", MediaKind.MOVIE)
    private val catalogue = listOf(movie, series, english)

    @Test fun arabicAndTypeMatching() = runBlocking {
        assertEquals(listOf(movie), ContentRequestSearch.find(catalogue, "الابطال", MediaKind.MOVIE))
        assertEquals(listOf(series), ContentRequestSearch.find(catalogue, "الابطال", MediaKind.SERIES))
    }

    @Test fun punctuationAndMissing() = runBlocking {
        assertEquals(listOf(english), ContentRequestSearch.find(catalogue, "spider man", MediaKind.MOVIE))
        assertTrue(ContentRequestSearch.find(catalogue, "غير موجود", MediaKind.MOVIE).isEmpty())
        assertFalse(ContentRequestSearch.validTitle("!!"))
    }
}
