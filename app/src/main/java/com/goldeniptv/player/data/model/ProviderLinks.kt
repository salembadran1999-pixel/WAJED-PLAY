package com.goldeniptv.player.data.model

import com.goldeniptv.player.data.network.ServerCompatibility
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

    fun liveUrl(c: XtreamCredentials, id: String, extension: String): String =
        buildLive(http(c.serverUrl), c.username, c.password, id, extension, ServerCompatibility.liveStyle(c.serverUrl))

    private fun buildLive(base: HttpUrl, user:String, pass:String, id:String, ext:String, style:String):String {
        val b = base.newBuilder().query(null).fragment(null)
        if (style !in setOf("legacy", "legacy_extension")) b.addPathSegment("live")
        b.addPathSegment(user).addPathSegment(pass)
        val file = if (style in setOf("legacy", "extensionless")) id else "$id.$ext"
        return b.addPathSegment(file).build().toString()
    }

    private data class LiveParts(val base: HttpUrl, val user: String, val pass: String, val ext: String, val style: String)
    private fun liveParts(item: MediaItem, candidate: String = item.streamUrl): LiveParts? {
        if (item.kind != MediaKind.LIVE || '|' !in item.sourceKey) return null
        val base = item.sourceKey.substringBefore('|').toHttpUrlOrNull() ?: return null
        val url = candidate.toHttpUrlOrNull() ?: return null
        if (url.query != null || url.fragment != null || url.scheme != base.scheme || url.host != base.host || url.port != base.port) return null
        val prefix = base.pathSegments.dropLastWhile { it.isEmpty() }
        var tail = url.pathSegments.drop(prefix.size)
        if (url.pathSegments.take(prefix.size) != prefix) return null
        val standard = tail.size == 4 && tail[0] == "live"
        if (standard) tail = tail.drop(1)
        if (tail.size != 3 || tail[0] != item.sourceKey.substringAfter('|')) return null
        val file = tail[2]
        if (file !in listOf(item.id, "${item.id}.ts", "${item.id}.m3u8")) return null
        val hasExtension = file != item.id
        val ext = if (hasExtension) file.substringAfterLast('.') else item.extension.takeIf { it in setOf("ts","m3u8") } ?: "ts"
        val style = if (standard) { if (hasExtension) "standard" else "extensionless" }
            else { if (hasExtension) "legacy_extension" else "legacy" }
        return LiveParts(base, tail[0], tail[1], ext, style)
    }

    /** Apply saved shape to existing cached listings; do not touch signed or external direct links. */
    fun preferred(item: MediaItem): MediaItem {
        val p = liveParts(item) ?: return item
        val config = ServerCompatibility.profile(p.base.toString())
        val ext = config.liveExtension.takeUnless { it == "auto" } ?: p.ext
        val style = ServerCompatibility.liveStyle(p.base.toString())
        // With no learned or explicit preferences preserve an original nonstandard provider URL.
        val selected = if (config.liveStyle == "auto" && style == "standard" && p.style != "standard") p.style else style
        val target = buildLive(p.base, p.user, p.pass, item.id, ext, selected)
        return item.copy(streamUrl = target, extension = ext)
    }

    fun recordPlaying(item: MediaItem, url: String) {
        val original = liveParts(item) ?: return
        val actual = liveParts(item, url) ?: return
        if (original.user == actual.user && original.pass == actual.pass)
            ServerCompatibility.recordLive(actual.base.toString(), actual.style)
    }

    // Only change the shape of generated same-origin paths. Signed/CDN/M3U links stay intact.
    fun alternatives(item: MediaItem): List<String> {
        val p = liveParts(item)
        if (p != null) {
            val alternate = if (p.ext == "ts") "m3u8" else "ts"
            val variants = if (p.style == "standard") listOf("standard" to alternate, "extensionless" to p.ext, "legacy" to p.ext)
                else listOf("standard" to p.ext, "standard" to alternate, "legacy_extension" to p.ext)
            return variants.map { (style, ext) -> buildLive(p.base,p.user,p.pass,item.id,ext,style) }
                .filter { it != item.streamUrl }.distinct()
        }
        // On-demand: only omit the known extension of an ordinary generated path.
        if (item.kind !in setOf(MediaKind.MOVIE, MediaKind.EPISODE) || '|' !in item.sourceKey) return emptyList()
        val base = item.sourceKey.substringBefore('|').toHttpUrlOrNull() ?: return emptyList()
        val url = item.streamUrl.toHttpUrlOrNull() ?: return emptyList()
        val prefix = base.pathSegments.dropLastWhile { it.isEmpty() }
        val tail = url.pathSegments.drop(prefix.size)
        val type = if (item.kind == MediaKind.MOVIE) "movie" else "series"
        if (url.scheme != base.scheme || url.host != base.host || url.port != base.port || url.query != null || url.fragment != null ||
            url.pathSegments.take(prefix.size) != prefix || tail.size != 4 || tail[0] != type ||
            tail[1] != item.sourceKey.substringAfter('|') || tail[3].substringBeforeLast('.', "") != item.id ||
            tail[3].substringAfterLast('.') !in setOf("mp4","mkv","avi","mov","m4v","ts","webm","m3u8")) return emptyList()
        return listOf(url.newBuilder().setPathSegment(url.pathSegments.lastIndex,item.id).build().toString())
    }
}
