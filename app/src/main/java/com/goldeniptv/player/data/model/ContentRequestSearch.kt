package com.goldeniptv.player.data.model

import java.text.Normalizer
import java.util.Locale
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/** Search the actual provider catalogue, including entries hidden from the active profile. */
internal object ContentRequestSearch {
    private val marks = Regex("[\\p{M}ـ]+")
    private val spaces = Regex("[\\s\\p{Z}]+")
    fun titleKey(text: String): String = Normalizer.normalize(text, Normalizer.Form.NFD)
        .lowercase(Locale.ROOT).replace(marks, "")
        .replace(spaces, " ").trim()

    suspend fun find(catalogue: List<MediaItem>, title: String, kind: MediaKind): List<MediaItem> {
        val query = titleKey(title)
        if (query.isBlank()) return emptyList()
        val context = currentCoroutineContext()
        return buildList {
            for ((i, item) in catalogue.withIndex()) {
                if (i % 256 == 0) context.ensureActive()
                if (item.kind != kind) continue
                val normalized = titleKey(item.title)
                if (normalized == query) add(item)
            }
        }
    }

    fun validTitle(title: String) = titleKey(title).length >= 2 && titleKey(title).any { it.isLetterOrDigit() } && title.trim().length <= 180
}
