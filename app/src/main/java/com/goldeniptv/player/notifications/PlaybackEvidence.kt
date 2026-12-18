package com.goldeniptv.player.notifications

/**
 * Main-thread playback proof. READY alone, a paused player, seeking, or
 * the first frame without continued playback never counts as success.
 */
internal class PlaybackEvidence {
    private var hasFrame = false
    private var previousTime = -1L
    private var previousPosition = -1L
    private var continuousMs = 0L
    private var lastSuccessAt = -1L

    fun renderedFrame() { hasFrame = true }

    fun reset() {
        hasFrame = false
        previousTime = -1L
        previousPosition = -1L
        continuousMs = 0L
    }

    fun sample(nowMs: Long, playing: Boolean, positionMs: Long): Boolean {
        val elapsed = nowMs - previousTime
        val advance = positionMs - previousPosition
        val valid = hasFrame && playing && previousTime >= 0L && previousPosition >= 0L &&
            elapsed in 1L..2_500L && advance in 1L..(elapsed * 2 + 250L)
        previousTime = nowMs
        previousPosition = positionMs
        if (!valid) {
            continuousMs = 0L
            return false
        }
        continuousMs = (continuousMs + minOf(advance, elapsed)).coerceAtMost(5_000L)
        if (continuousMs < 5_000L) return false
        if (lastSuccessAt >= 0L && nowMs - lastSuccessAt < 15_000L) return false
        lastSuccessAt = nowMs
        return true
    }
}
