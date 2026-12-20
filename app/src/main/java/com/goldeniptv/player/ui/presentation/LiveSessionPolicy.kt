package com.goldeniptv.player.ui.presentation

internal enum class ResumeMode { NONE, REMOTE, MANUAL }

internal object SessionResumePolicy {
    fun choose(mode: String?, hasRemote: Boolean, hasManual: Boolean): ResumeMode = when (mode) {
        "disabled" -> ResumeMode.NONE
        "remote" -> if (hasRemote) ResumeMode.REMOTE else ResumeMode.NONE
        "manual" -> if (hasManual) ResumeMode.MANUAL else ResumeMode.NONE
        else -> when {
            hasRemote -> ResumeMode.REMOTE
            hasManual -> ResumeMode.MANUAL
            else -> ResumeMode.NONE
        }
    }
}

internal object LiveChannelPolicy {
    /** Find the next permitted channel without allocating a new filtered queue. */
    fun nextVisible(index: Int, size: Int, direction: Int, allowed: (Int) -> Boolean): Int? {
        if (size < 2 || index !in 0 until size || direction == 0 || !allowed(index)) return null
        var cursor = index
        repeat(size - 1) {
            cursor = adjacent(cursor, size, direction) ?: return null
            if (allowed(cursor)) return cursor
        }
        return null
    }

    /** Wrap in the currently displayed playlist; never jump to another package. */
    fun adjacent(index: Int, size: Int, direction: Int): Int? {
        if (size < 2 || index !in 0 until size || direction == 0) return null
        return (index + (if (direction > 0) 1 else -1) + size) % size
    }
}
