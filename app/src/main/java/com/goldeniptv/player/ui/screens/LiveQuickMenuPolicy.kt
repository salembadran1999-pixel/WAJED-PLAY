package com.goldeniptv.player.ui.screens

import com.goldeniptv.player.data.model.EpgProgram
import com.goldeniptv.player.data.model.MediaItem

internal fun sameLiveChannel(a: MediaItem, b: MediaItem): Boolean =
    a.id == b.id && a.sourceKey == b.sourceKey && a.kind == b.kind

internal fun currentAndNextProgram(programs: List<EpgProgram>, now: Long): Pair<EpgProgram?, EpgProgram?> =
    programs.firstOrNull { it.startEpochMs <= now && it.endEpochMs > now } to
        programs.firstOrNull { it.startEpochMs > now }

internal fun numberedLiveChannel(queue: List<MediaItem>, digits: String): MediaItem? =
    digits.toIntOrNull()?.takeIf { it > 0 }?.let { queue.getOrNull(it - 1) }
