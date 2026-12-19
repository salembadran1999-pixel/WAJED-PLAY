package com.goldeniptv.player.data.model

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.json.JSONObject

/** Keep any panel subdirectory and port. Never copy query secrets into a server label. */
object ProviderLinks {
    fun http(value: String): HttpUrl {
        val raw = value.trim()
        require(raw.isNotEmpty())
        val full = if ("://" in raw) raw else "https://$raw"
        val url = requireNotNull(full.toHttpUrlOrNull())
        require(url.username.isEmpty() && url.password.isEmpty())
        return url
    }

    fun credentials(raw: String, username: String, password: String): XtreamCredentials {
        val url = http(raw)
        val segments = url.pathSegments.dropLastWhile { it.isBlank() }
        val drop = when {
            segments.lastOrNull()?.lowercase() in setOf("get.php","player_api.php","xmltv.php","panel_api.php") -> 1
            else -> 0
        }
        val builder = url.newBuilder().query(null).fragment(null).encodedPath("/")
        segments.dropLast(drop).forEach { builder.addPathSegment(it) }
        val user = username.trim().ifBlank { url.queryParameter("username").orEmpty() }
        val pass = password.ifBlank { url.queryParameter("password").orEmpty() }
        require(user.isNotBlank() && pass.isNotBlank())
        val output = url.queryParameter("output")?.lowercase()
        return XtreamCredentials(builder.build().toString().trimEnd('/'), user, pass,
            when (output) { "m3u8", "hls" -> "m3u8"; "ts","mpegts" -> "ts"; else -> "" })
    }

    fun guide(c: XtreamCredentials) = http(c.serverUrl).newBuilder().addPathSegment("xmltv.php")
        .addQueryParameter("username",c.username).addQueryParameter("password",c.password).build().toString()

    fun direct(row: JSONObject, base: String): String? {
        for (field in listOf("direct_source","stream_url","play_url","url")) {
            val text = row.optString(field).trim()
            if (text.isEmpty() || text.equals("null", true)) continue
            val url = text.toHttpUrlOrNull() ?: if (text.startsWith("/") && !text.startsWith("//"))
                base.toHttpUrlOrNull()?.resolve(text) else null
            if (url != null && url.username.isBlank() && url.password.isBlank()) return url.toString()
        }
        return null
    }

    fun extension(url: String?, fallback: String): String {
        val ext = url?.substringBefore('?')?.substringBefore('#')?.substringAfterLast('/')?.substringAfterLast('.', "")?.lowercase()
        if (ext in listOf("ts","m3u8","mpd","mp4","mkv","webm","avi","m4v","mov","aac","mp3")) return ext.orEmpty()
        val raw = fallback.trim().trimStart('.').lowercase()
        return when (raw) {
            "hls" -> "m3u8"
            "mpegts" -> "ts"
            "null","" -> ""
            else -> raw.takeIf { it.length <= 8 && it.all(Char::isLetterOrDigit) }.orEmpty()
        }
    }

    // Only change the shape of an Xtream live path on the same origin.
    fun alternatives(item: MediaItem): List<String> {
        if (item.kind != MediaKind.LIVE || '|' !in item.sourceKey) return emptyList()
        val base = item.sourceKey.substringBefore('|').toHttpUrlOrNull() ?: return emptyList()
        val url = item.streamUrl.toHttpUrlOrNull() ?: return emptyList()
        if (url.query != null || url.scheme != base.scheme || url.host != base.host || url.port != base.port) return emptyList()
        val prefix = base.pathSegments.dropLastWhile { it.isEmpty() }
        val tail = url.pathSegments.drop(prefix.size)
        if (url.pathSegments.take(prefix.size) != prefix || tail.size != 4 || tail[0] != "live" ||
            tail[1] != item.sourceKey.substringAfter('|') || tail[3] !in listOf("${item.id}.ts", "${item.id}.m3u8")) return emptyList()
        val last = url.pathSegments.lastIndex
        val alternate = if (tail[3].endsWith(".ts")) "m3u8" else "ts"
        return listOf(
            url.newBuilder().setPathSegment(last, "${item.id}.$alternate").build().toString(),
            url.newBuilder().setPathSegment(last, item.id).build().toString(),
            url.newBuilder().setPathSegment(last, item.id).removePathSegment(prefix.size).build().toString()
        )
    }
}
