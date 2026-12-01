package com.goldeniptv.player.data.model

/** Orders catalogue entries by provider-added or last-modified time without inventing dates. */
object MediaRecency {
    fun newestFirst(items: List<MediaItem>): List<MediaItem> =
        items.withIndex()
            .sortedWith(
                compareBy<IndexedValue<MediaItem>> { if (it.value.catalogueTimestampMs > 0L) 0 else 1 }
                    .thenByDescending { it.value.catalogueTimestampMs }
                    .thenBy { it.index }
            )
            .map { it.value }
}
