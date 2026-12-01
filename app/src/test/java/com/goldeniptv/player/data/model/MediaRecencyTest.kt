package com.goldeniptv.player.data.model

import org.junit.Assert.assertEquals
import org.junit.Test

class MediaRecencyTest {
    @Test
    fun sortsKnownCatalogueDatesNewestFirst() {
        val items = listOf(
            item("old", 1_700_000_000_000L),
            item("new", 1_800_000_000_000L),
            item("middle", 1_750_000_000_000L)
        )

        assertEquals(listOf("new", "middle", "old"), MediaRecency.newestFirst(items).map { it.id })
    }

    @Test
    fun keepsUndatedItemsAfterDatedItemsAndPreservesTheirSourceOrder() {
        val items = listOf(
            item("undated-first", 0L),
            item("dated", 1_800_000_000_000L),
            item("undated-second", 0L)
        )

        assertEquals(
            listOf("dated", "undated-first", "undated-second"),
            MediaRecency.newestFirst(items).map { it.id }
        )
    }

    private fun item(id: String, catalogueTimestampMs: Long) = MediaItem(
        id = id,
        title = id,
        kind = MediaKind.MOVIE,
        catalogueTimestampMs = catalogueTimestampMs
    )
}
