package com.goldeniptv.player.data.model

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.util.Locale

/** Worker-only helpers; retain provider order and stop scans when a new query replaces them. */
internal object CatalogueSearch {
    suspend fun filter(items: List<MediaItem>, term: String, category: Boolean, limit: Int = Int.MAX_VALUE, kind: MediaKind? = null): List<MediaItem> {
        if (limit <= 0) return emptyList()
        val query = term.trim()
        if (query.isEmpty() && kind == null) return if (limit >= items.size) items else items.take(limit)
        val context = currentCoroutineContext()
        return buildList {
            for ((index, item) in items.withIndex()) {
                if (index % 256 == 0) context.ensureActive()
                if (kind != null && item.kind != kind) continue
                if (item.title.contains(query, ignoreCase = true) ||
                    (category && item.category.contains(query, ignoreCase = true))) {
                    add(item)
                    if (size >= limit) break
                }
            }
        }
    }

    fun byName(items: List<MediaItem>, descending: Boolean = false): List<MediaItem> {
        val order = compareBy<Pair<String, MediaItem>> { it.first }
        return items.map { it.title.lowercase(Locale.ROOT) to it }
            .sortedWith(if (descending) order.reversed() else order).map { it.second }
    }
}
