package com.goldeniptv.player.ui.screens

import okhttp3.HttpUrl
import okhttp3.Request
import java.io.IOException

internal class MediaRedirectException : IOException("Unsafe or excessive media redirect.")

/** Media GET only: follow the provider's Location, not a client-generated
 * alternate host. API/authentication requests do not use this policy. */
internal object PlaybackRedirectPolicy {
    private val statuses = setOf(301, 302, 303, 307, 308)
    fun isRedirect(code: Int) = code in statuses

    fun resolve(from: HttpUrl, location: String): HttpUrl? {
        if (location.isBlank() || location.any { it.isISOControl() || it == '\\' }) return null
        val target = from.resolve(location) ?: return null
        if (target.username.isNotEmpty() || target.password.isNotEmpty() || target.fragment != null) return null
        if (from.isHttps && !target.isHttps) return null
        // A stream provider may redirect to a CDN or a different playback port.
        // Never copy the original path/query to a new origin.
        return target
    }

    fun next(request: Request, location: String?, status: Int, hop: Int): Request {
        if (!isRedirect(status) || hop !in 1..5 || request.method !in setOf("GET", "HEAD"))
            throw MediaRedirectException()
        val target = location?.let { resolve(request.url, it) } ?: throw MediaRedirectException()
        val builder = request.newBuilder().url(target)
        if (request.url.host != target.host || request.url.port != target.port || request.url.scheme != target.scheme) {
            builder.removeHeader("Authorization").removeHeader("Cookie").removeHeader("Proxy-Authorization")
                .removeHeader("Host").removeHeader("Referer").removeHeader("Origin")
        }
        return builder.build()
    }
}
