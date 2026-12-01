package com.goldeniptv.player.data.model

import org.junit.Assert.assertEquals
import org.junit.Test

class CategoryOrderingTest {
    @Test
    fun preservesProviderCategoryOrderInsteadOfAlphabeticalOrder() {
        val items = listOf(
            item("1", "Z Movies", "cat-z", 0),
            item("2", "A Movies", "cat-a", 1),
            item("3", "M Movies", "cat-m", 2)
        )

        val result = CategoryOrdering.build(items)

        assertEquals(listOf("Z Movies", "A Movies", "M Movies"), result.map { it.label })
    }

    @Test
    fun keepsDifferentProviderIdsSeparateWhenNamesMatch() {
        val items = listOf(
            item("1", "Sports", "category-10", 0),
            item("2", "Sports", "category-22", 1)
        )

        val result = CategoryOrdering.build(items)

        assertEquals(2, result.size)
        assertEquals(listOf("LIVE:category-10", "LIVE:category-22"), result.map { it.key })
    }

    @Test
    fun usesFirstSeenOrderWhenProviderOrderIsUnavailable() {
        val items = listOf(
            item("1", "Drama", "", Int.MAX_VALUE),
            item("2", "News", "", Int.MAX_VALUE),
            item("3", "Drama", "", Int.MAX_VALUE)
        )

        val result = CategoryOrdering.build(items)

        assertEquals(listOf("Drama", "News"), result.map { it.label })
        assertEquals(listOf(2, 1), result.map { it.count })
    }

    private fun item(
        id: String,
        category: String,
        categoryId: String,
        categoryOrder: Int
    ) = MediaItem(
        id = id,
        title = "Item $id",
        kind = MediaKind.LIVE,
        category = category,
        categoryId = categoryId,
        categoryOrder = categoryOrder
    )
}
