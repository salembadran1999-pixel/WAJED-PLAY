package com.goldeniptv.player.data.model

/** Built on a worker from an already visibility-filtered catalogue. */
internal class CatalogueSection(
    input: List<MediaItem>,
    byName: Boolean = false,
    descending: Boolean = false
) {
    val categories = CategoryOrdering.build(input)
    val items = if (!byName) input else {
        val order = compareBy<MediaItem> { it.title.lowercase(java.util.Locale.ROOT) }
        input.sortedWith(if (descending) order.reversed() else order)
    }
    private val byCategory = items.groupBy { it.categoryKey }
    private val bySource = HashMap<String, MutableMap<String, Int>>()

    init {
        items.forEachIndexed { index, item ->
            bySource.getOrPut(item.sourceKey) { HashMap() }[item.id] = index
        }
    }

    fun category(key: String) = byCategory[key].orEmpty()
    fun hasSource(source: String) = source in bySource

    private fun position(item: MediaItem): Int? =
        bySource[item.sourceKey]?.get(item.id)?.takeIf { items[it].kind == item.kind }

    fun current(item: MediaItem): MediaItem? = position(item)?.let { items[it] }

    // Only walk saved favorites. Preserve provider order and use the fresh URLs.
    fun favorites(saved: List<MediaItem>): List<MediaItem> =
        if (saved.isEmpty()) emptyList()
        else saved.mapNotNull(::position).distinct().sorted().map { items[it] }
}

internal class CatalogueIndex(
    val visible: List<MediaItem>,
    sortLive: Boolean = false,
    descending: Boolean = false
) {
    private val sections = visible.groupBy { it.kind }.let { groups ->
        mapOf(
            "LIVE" to CatalogueSection(groups[MediaKind.LIVE].orEmpty(), sortLive, descending),
            "MOVIES" to CatalogueSection(groups[MediaKind.MOVIE].orEmpty()),
            "SERIES" to CatalogueSection(groups[MediaKind.SERIES].orEmpty())
        )
    }

    operator fun get(tab: String) = sections[tab]
}
