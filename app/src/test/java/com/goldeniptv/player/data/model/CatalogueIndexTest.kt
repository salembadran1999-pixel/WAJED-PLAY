package com.goldeniptv.player.data.model

import org.junit.Assert.*
import org.junit.Test

class CatalogueIndexTest {
    private val movie = MediaItem("1", "Film", MediaKind.MOVIE, streamUrl = "fresh", sourceKey = "a")
    private val other = movie.copy(id = "2", title = "Other", categoryId = "2")
    private val series = movie.copy(kind = MediaKind.SERIES)
    private val live = movie.copy(kind = MediaKind.LIVE)

    @Test fun lookupIncludesSourceAndKind() {
        val movies = CatalogueIndex(listOf(movie, series, live))["MOVIES"]!!
        assertSame(movie, movies.current(movie.copy(streamUrl = "old")))
        assertNull(movies.current(series))
        assertNull(movies.current(movie.copy(sourceKey = "other")))
        assertTrue(movies.favorites(emptyList()).isEmpty())
    }

    @Test fun providerOrderAndNoDuplicates() {
        val movies = CatalogueSection(listOf(movie, other))
        assertEquals(listOf(movie, other), movies.favorites(listOf(other, movie, other, series)))
        assertEquals(listOf(other), movies.category(other.categoryKey))
        assertTrue(movies.category("missing").isEmpty())
    }

    @Test fun liveSortKeepsCategoryOrderAndMovieOrder() {
        val first = live.copy(title = "Zoo", categoryId = "a")
        val second = live.copy(id = "2", title = "ABC", categoryId = "b")
        val index = CatalogueIndex(listOf(first, second, other, movie), sortLive = true)
        assertEquals(listOf(second, first), index["LIVE"]!!.items)
        assertEquals(first.categoryKey, index["LIVE"]!!.categories.first().key)
        assertEquals(listOf(other, movie), index["MOVIES"]!!.items)
        assertEquals(listOf(first, second), CatalogueIndex(listOf(first, second), true, true)["LIVE"]!!.items)
    }

    @Test fun tabSwitchesReusePreparedSections() {
        val index = CatalogueIndex(listOf(movie, live, series))
        val movies = index["MOVIES"]!!
        repeat(100) {
            assertEquals(1, index["LIVE"]!!.items.size)
            assertSame(movies, index["MOVIES"])
            assertSame(movies.category(movie.categoryKey), index["MOVIES"]!!.category(movie.categoryKey))
        }
        assertTrue(CatalogueIndex(emptyList())["MOVIES"]!!.items.isEmpty())
    }
}
