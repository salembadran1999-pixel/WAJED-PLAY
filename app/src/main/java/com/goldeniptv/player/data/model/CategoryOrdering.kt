package com.goldeniptv.player.data.model

/** Preserve provider order, with first occurrence breaking ties. */
object CategoryOrdering {
    private class Count(val first: MediaItem, var minOrder: Int, var size: Int = 0)

    fun build(items: List<MediaItem>): List<MediaCategoryOption> {
        val counts = LinkedHashMap<String, Count>()
        for (item in items) {
            val count = counts.getOrPut(item.categoryKey) { Count(item, item.categoryOrder) }
            count.size++
            count.minOrder = minOf(count.minOrder, item.categoryOrder)
        }
        return counts.entries.mapIndexed { i, (key, group) ->
            MediaCategoryOption(key, group.first.category.trim().ifBlank { "Uncategorized" },
                group.size, group.minOrder, i)
        }.sortedWith(compareBy<MediaCategoryOption> { it.order }.thenBy { it.firstSeenIndex })
    }
}
