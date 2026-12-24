package com.goldeniptv.player.data.model

/**
 * Resume is offered only for movies and individual episodes with a meaningful,
 * incomplete saved position. Live streams and series containers are never resumed.
 */
fun shouldOfferResume(
    kind: MediaKind,
    positionMs: Long,
    durationMs: Long
): Boolean {
    if (kind != MediaKind.MOVIE && kind != MediaKind.EPISODE) return false
    if (positionMs < 10_000L || durationMs <= 0L) return false
    if (positionMs >= durationMs) return false

    val remainingMs = durationMs - positionMs
    val progress = positionMs.toDouble() / durationMs.toDouble()
    return remainingMs > 30_000L && progress < 0.95
}

/** Resolve history against the current subscription. Never guess when titles collide. */
internal fun resumeParentSeries(episode: MediaItem, visible: List<MediaItem>): MediaItem? {
    if (episode.kind != MediaKind.EPISODE) return null
    return visible.singleOrNull { series ->
        series.kind == MediaKind.SERIES && series.sourceKey == episode.sourceKey &&
            (if (episode.parentSeriesId.isNotBlank()) series.id == episode.parentSeriesId
            else episode.title.startsWith(series.title + " -", ignoreCase = true))
    }
}
