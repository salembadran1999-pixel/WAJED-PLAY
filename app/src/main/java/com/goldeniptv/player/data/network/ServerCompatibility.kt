package com.goldeniptv.player.data.network

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.json.JSONObject

/** In-memory, bounded hints. No credentials, tokens, or stream URLs are persisted. */
internal object ServerCompatibility {
    data class Profile(val api: String = "auto", val liveStyle: String = "auto", val liveExtension: String = "auto")
    private val profiles = linkedMapOf<String, Profile>()
    private val apiSuccess = linkedMapOf<String, String>()
    private val liveSuccess = linkedMapOf<String, String>()
    private fun key(base: String) = base.toHttpUrlOrNull()?.newBuilder()?.query(null)?.fragment(null)
        ?.build()?.toString()?.trimEnd('/') ?: ""
    @Synchronized fun configure(base: String, data: JSONObject?) {
        val k = key(base)
        if (k.isEmpty() || data == null) return
        val p = Profile(
            data.optString("api").takeIf { it in setOf("auto", "player_api.php", "panel_api.php") } ?: "auto",
            data.optString("live_style").takeIf { it in setOf("auto", "standard", "legacy", "legacy_extension", "extensionless") } ?: "auto",
            data.optString("live_extension").takeIf { it in setOf("auto", "ts", "m3u8") } ?: "auto"
        )
        if (profiles[k] != p) { apiSuccess.remove(k); liveSuccess.remove(k) }
        put(profiles, k, p)
        val hint = data.optString("api_hint")
        if (p.api == "auto" && hint in setOf("player_api.php","panel_api.php")) put(apiSuccess,k,hint)
    }
    @Synchronized fun profile(base: String): Profile = profiles[key(base)] ?: Profile()
    @Synchronized fun apiRoutes(base: String): List<String> {
        val p = profile(base)
        if (p.api != "auto") return listOf(p.api)
        return listOfNotNull(apiSuccess[key(base)], "player_api.php", "panel_api.php").distinct()
    }
    @Synchronized fun recordApi(base: String, route: String) {
        if (profile(base).api == "auto") put(apiSuccess, key(base), route)
    }
    @Synchronized fun liveStyle(base: String): String {
        val p = profile(base)
        return if (p.liveStyle != "auto") p.liveStyle else liveSuccess[key(base)] ?: "standard"
    }
    @Synchronized fun recordLive(base: String, style: String) {
        if (profile(base).liveStyle == "auto") put(liveSuccess, key(base), style)
    }
    private fun <T> put(map: MutableMap<String,T>, k: String, v:T) {
        if (k.isEmpty()) return
        if (map.size >= 64 && k !in map) map.remove(map.keys.first())
        map[k] = v
    }

    /** Credentials may only go to the configured origin, or an HTTP-to-HTTPS upgrade on the same host. */
    fun safeApiRedirect(from: HttpUrl, location: String): HttpUrl? {
        val target = from.resolve(location) ?: return null
        if (target.username.isNotEmpty() || target.password.isNotEmpty() || target.host != from.host) return null
        val same = from.scheme == target.scheme && from.port == target.port
        val upgrade = from.scheme == "http" && target.scheme == "https" &&
            (from.port == target.port || (from.port == 80 && target.port == 443))
        return if (same || upgrade) {
            if (target.query == null && from.encodedQuery != null) target.newBuilder().encodedQuery(from.encodedQuery).build() else target
        } else null
    }
}
