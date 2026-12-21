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

    /** Delay for two bounded live reconnect attempts after Media3 exhausts its own retries. */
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
