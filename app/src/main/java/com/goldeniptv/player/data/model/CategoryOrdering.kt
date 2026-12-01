package com.goldeniptv.player.data.model

/**
 * Builds the category sidebar without alphabetically reordering provider data.
 *
 * Xtream categories use their API response position. M3U categories use their
 * first occurrence in the playlist. Categories with different provider IDs
 * remain distinct even when their display names are identical.
 */
object CategoryOrdering {
    fun build(items: List<MediaItem>): List<MediaCategoryOption> {
        val grouped = LinkedHashMap<String, MutableList<MediaItem>>()
        items.forEach { item ->
            grouped.getOrPut(item.categoryKey) { mutableListOf() }.add(item)
        }

        return grouped.entries.mapIndexed { firstSeenIndex, entry ->
            val categoryItems = entry.value
            val first = categoryItems.first()
            MediaCategoryOption(
                key = entry.key,
                label = first.category.trim().ifBlank { "Uncategorized" },
                count = categoryItems.size,
                order = categoryItems.minOfOrNull { it.categoryOrder } ?: Int.MAX_VALUE,
                firstSeenIndex = firstSeenIndex
            )
        }.sortedWith(
            compareBy<MediaCategoryOption> { it.order }
                .thenBy { it.firstSeenIndex }
        )
    }
}
