package com.goldeniptv.player.data.model

import java.text.Normalizer
import java.util.Locale
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/** Search the actual provider catalogue, including entries hidden from the active profile. */
internal object ContentRequestSearch {
    private val marks = Regex("[\\p{M}ـ]+")
    private val separators = Regex("[^\\p{L}\\p{N}]+")
    private fun normalize(text: String): String = Normalizer.normalize(text, Normalizer.Form.NFKD)
        .lowercase(Locale.ROOT).replace(marks, "")
        .replace('أ', 'ا').replace('إ', 'ا').replace('آ', 'ا').replace('ى', 'ي')
        .replace(separators, " ").trim()

    suspend fun find(catalogue: List<MediaItem>, title: String, kind: MediaKind): List<MediaItem> {
        val query = normalize(title)
        if (query.isBlank()) return emptyList()
        val words = query.split(' ')
        val context = currentCoroutineContext()
        return buildList {
            for ((i, item) in catalogue.withIndex()) {
                if (i % 256 == 0) context.ensureActive()
                if (item.kind != kind) continue
                val normalized = normalize(item.title)
                if (normalized.contains(query) || words.all { word -> normalized.contains(word) }) add(item)
            }
        }
    }

    fun validTitle(title: String) = normalize(title).length >= 2 && title.trim().length <= 180
}
