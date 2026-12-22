package com.goldeniptv.player.data.model

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class CatalogueSearchTest {
    private val items = listOf(
        MediaItem("1", "Zulu", MediaKind.LIVE, category = "News"),
        MediaItem("2", "alpha", MediaKind.MOVIE, category = "Cinema"),
        MediaItem("3", "ALPHA", MediaKind.SERIES, category = "Drama")
    )
    @Test fun caseInsensitiveAndStable() = runBlocking {
        assertEquals(listOf("2", "3"), CatalogueSearch.filter(items, "ALPHA", false).map { it.id })
        assertEquals(listOf("1"), CatalogueSearch.filter(items, "news", true).map { it.id })
        assertTrue(CatalogueSearch.filter(items, "news", false).isEmpty())
        assertSame(items, CatalogueSearch.filter(items, " ", false))
        assertEquals(listOf("2"), CatalogueSearch.filter(items, "alpha", false, 1).map { it.id })
    }
    @Test fun filterKindBeforeLimitingResults() = runBlocking {
        assertEquals(listOf("3"), CatalogueSearch.filter(items, "alpha", false, 1, MediaKind.SERIES).map { it.id })
        assertEquals(listOf("2"), CatalogueSearch.filter(items, "alpha", false, kind = MediaKind.MOVIE).map { it.id })
        assertEquals(listOf("1"), CatalogueSearch.filter(items, "news", true, kind = MediaKind.LIVE).map { it.id })
        assertTrue(CatalogueSearch.filter(items, "news", true, kind = MediaKind.SERIES).isEmpty())
        assertEquals(listOf("2"), CatalogueSearch.filter(items, "", false, kind = MediaKind.MOVIE).map { it.id })
    }
    @Test fun stableSortWithEqualTitles() {
        assertEquals(listOf("2", "3", "1"), CatalogueSearch.byName(items).map { it.id })
        assertEquals(listOf("1", "2", "3"), CatalogueSearch.byName(items, true).map { it.id })
    }
    @Test fun bigCatalogueResultsPreserveProviderOrder() = runBlocking {
        val large = List(80_000) { i -> items[0].copy(id = i.toString(), title = if (i % 500 == 0) "target" else "other") }
        val result = CatalogueSearch.filter(large, "target", false, 100)
        assertEquals(100, result.size)
        assertEquals("49500", result.last().id)
    }
}
