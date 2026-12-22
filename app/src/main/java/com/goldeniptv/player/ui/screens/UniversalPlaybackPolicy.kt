package com.goldeniptv.player.ui.screens

/** Recognized subscription URLs; alternative protocols are not supported by the Lite internal player. */
internal object UniversalPlaybackPolicy {
    private val standard = setOf("http", "https", "rtsp")
    private val alternate = setOf("rtmp", "rtmps", "rtmpt", "rtsps", "udp", "rtp", "srt", "mms", "mmsh")
    private val extensions = setOf("m3u8", "mpd", "ts", "m2ts", "mts", "mpegts", "mp4", "m4v", "mov",
        "mkv", "webm", "avi", "mpeg", "mpg", "vob", "flv", "f4v", "wmv", "asf", "3gp", "3g2",
        "ogv", "m4a", "mp3", "aac", "ac3", "ec3", "eac3", "wav", "flac", "ogg", "oga", "opus",
        "wma", "mka", "rm", "rmvb", "divx", "mxf")
    private fun scheme(url: String) = url.substringBefore("://", "").lowercase()
    fun allowed(url: String) = scheme(url) in standard || scheme(url) in alternate
    fun altFirst(url: String) = scheme(url) in alternate

    /** Retry transient HTTP failures only, not authentication, missing streams or rate limits. */
    fun transientHttpStatus(status: Int) = status in setOf(408, 500, 502, 503, 504)

    /** Buffer targets in milliseconds; bounded to avoid exhausting low-memory TV boxes. */
    data class BufferProfile(val min: Int, val max: Int, val start: Int, val rebuffer: Int, val targetBytes: Int)
    fun bufferProfile(lowRam: Boolean, live: Boolean, memoryClassMb: Int = 256): BufferProfile {
        // Target bytes are a loading threshold, not a guarantee or a hard heap cap.
        // A substantial reserve is useful only when the device can safely retain it.
        val heap = memoryClassMb.coerceIn(64, 1024)
        val budgetMb = if (lowRam) (heap / 3).coerceIn(24, 64) else (heap * 3 / 8).coerceIn(32, 192)
        val bytes = (if (live) minOf(budgetMb, 96) else budgetMb) * 1024 * 1024
        return when {
            lowRam && live -> BufferProfile(14_000, 32_000, 1_200, 4_500, bytes)
            lowRam -> BufferProfile(30_000, 90_000, 1_800, 5_000, bytes)
            live -> BufferProfile(28_000, 65_000, 1_500, 5_000, bytes)
            else -> BufferProfile(80_000, 180_000, 2_000, 6_000, bytes)
        }
    }

    /** Two bounded reconnects after Media3's own retries. Reset after stable playback. */
    fun reconnectDelayMs(attempt: Int): Long? = when (attempt) {
        0 -> 1_000L
        1 -> 3_000L
        else -> null
    }
    fun extension(url: String, hint: String): String {
        val path = url.substringBefore('?').substringBefore('#').substringAfterLast('/')
        val actual = path.substringAfterLast('.', "").lowercase()
        return if (actual in extensions) actual else hint.trim().trimStart('.').lowercase()
    }
    // Media3's stable PlaybackException error-code groups: parsing (300x), decoder (400x).
    // Do not automatically retry authentication, DRM, network or missing-file failures.
    fun decoderOrContainerError(code: Int) = code in 3001..3004 || code in 4001..4005
}
