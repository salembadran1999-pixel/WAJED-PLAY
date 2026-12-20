package com.goldeniptv.player.data.model

/** Stable descending provider time, undated entries last, preserving provider tie order. */
object MediaRecency {
    fun newestFirst(items: List<MediaItem>): List<MediaItem> =
        items.sortedWith(compareBy<MediaItem> { if (it.catalogueTimestampMs > 0L) 0 else 1 }
            .thenByDescending { it.catalogueTimestampMs })
}
