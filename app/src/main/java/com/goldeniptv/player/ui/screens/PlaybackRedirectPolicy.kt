package com.goldeniptv.player.ui.screens

import okhttp3.HttpUrl

/** Only same-origin redirects and a same-host HTTP-to-HTTPS upgrade are authorized. */
internal object PlaybackRedirectPolicy {
    fun resolve(from: HttpUrl, location: String): HttpUrl? {
        val target = from.resolve(location) ?: return null
        if (from.scheme !in setOf("http", "https") || target.scheme !in setOf("http", "https")) return null
        if (target.username.isNotEmpty() || target.password.isNotEmpty() || target.fragment != null) return null
        if (from.host != target.host) return null
        val sameOrigin = from.scheme == target.scheme && from.port == target.port
        val secureUpgrade = from.scheme == "http" && target.scheme == "https" &&
            (from.port == target.port || (from.port == 80 && target.port == 443))
        return target.takeIf { sameOrigin || secureUpgrade }
    }
}
