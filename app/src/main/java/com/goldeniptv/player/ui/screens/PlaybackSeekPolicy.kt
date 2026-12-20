package com.goldeniptv.player.ui.screens

/** Pure seek policy; unknown duration stays unbounded, and negative positions are never sent. */
internal object PlaybackSeekPolicy {
    fun relative(position: Long, delta: Long, duration: Long): Long {
        val start = position.coerceAtLeast(0L)
        val end = if (duration > 0L) duration else Long.MAX_VALUE
        val target = if (delta > 0L && start > Long.MAX_VALUE - delta) Long.MAX_VALUE
            else start + delta
        return target.coerceIn(0L, end)
    }
}
