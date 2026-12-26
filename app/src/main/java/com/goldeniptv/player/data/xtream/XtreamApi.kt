package com.goldeniptv.player.data.xtream

import com.goldeniptv.player.data.network.WAJED_USER_AGENT
import com.goldeniptv.player.data.network.ServerCompatibility
import com.goldeniptv.player.data.model.ProviderLinks
import com.goldeniptv.player.data.model.MediaItem
import com.goldeniptv.player.data.model.MediaDetails
import com.goldeniptv.player.data.model.MediaKind
import com.goldeniptv.player.data.model.XtreamAccount
import com.goldeniptv.player.data.model.XtreamCredentials
import com.goldeniptv.player.data.network.consumeCancellable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.async
import com.goldeniptv.player.data.model.inPlaybackOrder
import kotlinx.coroutines.withContext
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

class XtreamApi(
    private val client: OkHttpClient = OkHttpClient.Builder()
        // Six catalogue requests are launched together at login. Allow all of
        // them to reach the same Xtream host concurrently instead of queueing
        // the sixth request behind OkHttp's default per-host limit.
        .dispatcher(
            Dispatcher().apply {
                maxRequests = 24
                maxRequestsPerHost = 8
            }
        )
        .connectionPool(ConnectionPool(8, 5, TimeUnit.MINUTES))
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .callTimeout(35, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()
) {
    private val apiClient = client.newBuilder().followRedirects(false).followSslRedirects(false).build()

    private data class CategoryInfo(
        val id: String,
        val name: String,
        val order: Int
    )

    suspend fun authenticate(credentials: XtreamCredentials, requireExplicitAuth: Boolean = false): XtreamAccount = withContext(Dispatchers.IO) {
        val root = getJsonObject(credentials, emptyMap())
        val user = root.optJSONObject("user_info") ?: root.optJSONObject("data")?.optJSONObject("user_info")
            ?: throw IOException("The server did not return Xtream account information.")
        if (requireExplicitAuth || root.has("auth") || user.has("auth")) {
            val authValue = (user.opt("auth") ?: root.opt("auth"))?.toString()?.lowercase()
            if (authValue !in setOf("1", "true")) {
                throw IOException("The server rejected this username or password.")
            }
        }
        val status = user.optString("status", "Unknown").trim()
        if (requireExplicitAuth && status.lowercase() !in setOf("active", "trial")) {
            throw IOException("لم يؤكد السيرفر أن الاشتراك نشط.")
        }
        if (status.equals("Disabled", true) || status.equals("Banned", true) || status.equals("Expired", true)) {
            throw IOException("This Xtream account is $status.")
        }
        val expiry = user.optString("exp_date").toLongOrNull()
        if (expiry != null && expiry in 1_000_000_000L..9_999_999_999L && expiry <= System.currentTimeMillis()/1000L) throw IOException("This Xtream account is expired.")
        val activeConnections = listOf(
            "active_cons",
            "active_connections"
        ).firstNotNullOfOrNull { key ->
            if (!user.has(key) || user.isNull(key)) null
            else user.optString(key).toIntOrNull()?.takeIf { it >= 0 }
        }

        val trialValue = user.opt("is_trial")?.toString()?.lowercase()
        val isTrial = trialValue in setOf("1", "true", "yes")

        XtreamAccount(
            username = user.optString("username", credentials.username),
            status = status,
            expiresAt = user.optString("exp_date", ""),
            maxConnections = user.optString("max_connections", "0")
                .toIntOrNull() ?: 0,
            createdAt = user.optString("created_at", "").takeUnless { it == "null" }.orEmpty(),
            activeConnections = activeConnections,
            isTrial = isTrial,
            explicitlyVerified = (user.opt("auth") ?: root.opt("auth"))?.toString()?.lowercase() in setOf("1", "true") && status.lowercase() in setOf("active", "trial")
        )
    }

    // A refresh must preserve the previous catalogue if a section fails.
    suspend fun loadLibrary(credentials: XtreamCredentials, allowPartial: Boolean = false,
                    onPartial: (List<MediaKind>) -> Unit = {}): List<MediaItem> = withContext(Dispatchers.Default) {
        val sections = listOf(
            Triple(MediaKind.LIVE, "get_live_categories", "get_live_streams"),
            Triple(MediaKind.MOVIE, "get_vod_categories", "get_vod_streams"),
            Triple(MediaKind.SERIES, "get_series_categories", "get_series")
        )
        val tasks = sections.map { (kind, categories, streams) ->
            async {
                try {
                    // Keep the category data and streams together for filtering.
                    val labels = async { try { categoryMap(credentials, categories) }
                        catch (failure: IOException) { null } }
                    val data = streamArray(credentials, streams)
                    val names = labels.await() ?: throw IOException("تعذر تحميل تصنيفات القسم")
                    Result.success(mapStreams(credentials, data, kind, names))
                } catch (failure: IOException) {
                    Result.failure<List<MediaItem>>(failure)
                }
            }
        }
        val results = tasks.map { it.await() }
        val items = results.flatMap { it.getOrNull().orEmpty() }
        val failed = results.indices.filter { results[it].isFailure }
        if (failed.isNotEmpty()) {
            if (!allowPartial || items.isEmpty()) throw requireNotNull(results[failed.first()].exceptionOrNull())
            onPartial(failed.map { sections[it].first })
        }
        items
    }

    suspend fun loadSeriesEpisodes(credentials: XtreamCredentials, seriesId: String): List<MediaItem> =
        withContext(Dispatchers.IO) {
            val root = getJsonObject(credentials, mapOf("action" to "get_series_info", "series_id" to seriesId))
            val episodesObject = root.optJSONObject("episodes") ?: return@withContext emptyList()
            val result = mutableListOf<MediaItem>()
            val seasons = episodesObject.keys()
            while (seasons.hasNext()) {
                val seasonKey = seasons.next()
                val seasonEpisodes = episodesObject.optJSONArray(seasonKey) ?: continue
                for (index in 0 until seasonEpisodes.length()) {
                    val episode = seasonEpisodes.optJSONObject(index) ?: continue
                    val id = episode.optString("id")
                    if (id.isBlank()) continue
                    val direct = ProviderLinks.direct(episode, credentials.serverUrl)
                    val ext = ProviderLinks.extension(direct, episode.optString("container_extension")).ifBlank { "mp4" }
                    val info = episode.optJSONObject("info")
                    val title = episode.optString("title", "Episode $id")

                    val seasonNumber = seasonKey.toIntOrNull()
                        ?: Regex("""\d+""").find(seasonKey)?.value?.toIntOrNull()

                    val providerEpisodeNumber = episode.optString("episode_num")
                        .toIntOrNull()
                        ?.takeIf { it > 0 }

                    val titleEpisodeNumber = Regex(
                        """(?i)\bS\d{1,2}\s*[:._ -]?\s*E(\d{1,3})\b"""
                    ).find(title)?.groupValues?.getOrNull(1)?.toIntOrNull()

                    result += MediaItem(
                        id = id,
                        title = title,
                        kind = MediaKind.EPISODE,
                        streamUrl = direct ?: streamUrl(credentials, "series", id, ext),
                        category = "Season $seasonKey",
                        posterUrl = info?.optString("movie_image").orEmpty(),
                        extension = ext,
                        sourceKey = "${credentials.serverUrl}|${credentials.username}",
                        seasonNumber = seasonNumber,
                        parentSeriesId = seriesId,
                        episodeNumber = providerEpisodeNumber
                            ?: titleEpisodeNumber
                            ?: (index + 1)
                    )
                }
            }
            result.inPlaybackOrder()
        }

    private suspend fun categoryMap(credentials: XtreamCredentials, action: String): Map<String, CategoryInfo> =
        withContext(Dispatchers.IO) {
            val array = getJsonArray(credentials, mapOf("action" to action))
            buildMap {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val id = obj.optString("category_id")
                    if (id.isNotBlank()) {
                        put(
                            id,
                            CategoryInfo(
                                id = id,
                                name = obj.optString("category_name", "Uncategorized")
                                    .ifBlank { "Uncategorized" },
                                order = i
                            )
                        )
                    }
                }
            }
        }

    private suspend fun streamArray(credentials: XtreamCredentials, action: String): JSONArray =
        withContext(Dispatchers.IO) { getJsonArray(credentials, mapOf("action" to action)) }

    private suspend fun mapStreams(
        credentials: XtreamCredentials,
        array: JSONArray,
        kind: MediaKind,
        categories: Map<String, CategoryInfo>
    ): List<MediaItem> = buildList {
        val base = credentials.serverUrl.trim().trimEnd('/').toHttpUrlOrNullCompat()
            ?: throw IOException("Invalid server URL")
        val source = "${credentials.serverUrl}|${credentials.username}"
        val pathType = when (kind) {
            MediaKind.LIVE -> "live"
            MediaKind.MOVIE -> "movie"
            MediaKind.SERIES, MediaKind.EPISODE -> "series"
        }
        val streamBase = base.newBuilder().addPathSegment(pathType)
            .addPathSegment(credentials.username).addPathSegment(credentials.password).build()
        for (i in 0 until array.length()) {
            if (i % 256 == 0) currentCoroutineContext().ensureActive()
            val obj = array.optJSONObject(i) ?: continue
            val id = when (kind) {
                MediaKind.SERIES -> obj.optString("series_id")
                else -> obj.optString("stream_id")
            }
            if (id.isBlank()) continue
            val direct = if (kind == MediaKind.SERIES) null else ProviderLinks.direct(obj, credentials.serverUrl)
            val requested = if (kind == MediaKind.LIVE) ServerCompatibility.profile(credentials.serverUrl).liveExtension.takeUnless { it == "auto" } ?: credentials.preferredLiveExtension else ""
            val extension = ProviderLinks.extension(direct, requested.ifBlank { obj.optString("container_extension") })
                .ifBlank { if (kind == MediaKind.LIVE) "ts" else "mp4" }
            val categoryId = obj.optString("category_id")
            val categoryInfo = categories[categoryId]
            add(
                MediaItem(
                    id = id,
                    title = obj.optString("name").ifBlank { obj.optString("title", "Untitled") },
                    kind = kind,
                    streamUrl = if (kind == MediaKind.SERIES) "" else direct ?: if (kind == MediaKind.LIVE) ProviderLinks.liveUrl(credentials, id, extension) else streamBase.newBuilder().addPathSegment("$id.$extension").build().toString(),
                    category = categoryInfo?.name ?: "Uncategorized",
                    posterUrl = obj.optString("stream_icon", obj.optString("cover", "")),
                    logoUrl = obj.optString("stream_icon", ""),
                    epgId = obj.optString("epg_channel_id", ""),
                    extension = extension,
                    sourceKey = source,
                    categoryId = categoryInfo?.id ?: categoryId,
                    categoryOrder = categoryInfo?.order ?: Int.MAX_VALUE,
                    platformHints = if (kind == MediaKind.LIVE) emptyList() else buildList {
                        listOf("platform", "provider", "network", "networks", "streaming_platform", "watch_providers").forEach { field ->
                            val value = obj.optString(field).takeUnless { it.isBlank() || it == "null" }
                            if (value != null) add(value.take(500))
                        }
                    },
                    secondaryCategories = if (kind == MediaKind.LIVE) emptyList() else buildList {
                        val extraCategories = obj.optJSONArray("category_ids")
                        if (extraCategories != null) for (j in 0 until minOf(extraCategories.length(), 100)) {
                            categories[extraCategories.optString(j)]?.name?.let { add(it) }
                        }
                    },
                    details = if (kind == MediaKind.LIVE) MediaDetails() else parseDetails(obj),
                    catalogueTimestampMs = parseProviderTimestamp(obj.optString("added"))
                        .takeIf { it > 0L }
                        ?: parseProviderTimestamp(obj.optString("last_modified"))
                )
            )
        }
    }

    suspend fun loadMediaDetails(credentials: XtreamCredentials, item: MediaItem): MediaDetails = withContext(Dispatchers.IO) {
        val params = when (item.kind) {
            MediaKind.MOVIE -> mapOf("action" to "get_vod_info", "vod_id" to item.id)
            MediaKind.SERIES -> mapOf("action" to "get_series_info", "series_id" to item.id)
            else -> return@withContext item.details
        }
        val root = getJsonObject(credentials, params)
        parseDetails(root.optJSONObject("info") ?: root).withFallback(item.details)
    }

    private fun parseDetails(obj: JSONObject): MediaDetails {
        fun value(vararg keys: String): String = keys.firstNotNullOfOrNull {
            obj.optString(it).trim().takeUnless { v -> v.isEmpty() || v == "null" || v == "N/A" }
        }.orEmpty()
        return MediaDetails(
            plot = value("plot", "description").take(4000), cast = value("cast", "actors").take(500),
            genre = value("genre").take(150), year = value("year", "release_date", "releasedate").take(10),
            rating = value("rating", "rating_5based").take(15), duration = value("duration", "episode_run_time").take(30),
            poster = value("movie_image", "cover", "stream_icon").take(2000),
            tmdbId = value("tmdb_id", "tmdb", "tmdbId").toIntOrNull()?.takeIf { it > 0 },
            imdbId = value("imdb_id", "imdb", "imdbId").takeIf { Regex("tt[0-9]{5,12}").matches(it) }.orEmpty(),
            originalTitle = value("original_title", "original_name").take(120)
        )
    }

    private fun parseProviderTimestamp(value: String): Long {
        val raw = value.trim().toLongOrNull() ?: return 0L
        if (raw <= 0L) return 0L
        return if (raw < 100_000_000_000L) raw * 1_000L else raw
    }

    private fun streamUrl(credentials: XtreamCredentials, type: String, id: String, extension: String): String {
        val base = credentials.serverUrl.trim().trimEnd('/').toHttpUrlOrNullCompat()
            ?: throw IOException("Invalid server URL")
        return base.newBuilder()
            .addPathSegment(type)
            .addPathSegment(credentials.username)
            .addPathSegment(credentials.password)
            .addPathSegment("$id.${extension.ifBlank { "ts" }}")
            .build()
            .toString()
    }

    private suspend fun getJsonArray(credentials: XtreamCredentials, params: Map<String, String>): JSONArray {
        val body = execute(credentials, params)
        return try {
            val clean = body.trim().removePrefix("\uFEFF").trim()
            if (clean.startsWith("[")) JSONArray(clean) else {
                val objectBody = JSONObject(clean)
                val nested = listOf("data", "results", "streams", "categories", "series").firstNotNullOfOrNull { objectBody.optJSONArray(it) }
                nested ?: JSONArray().also { out ->
                    val keys = objectBody.keys().asSequence().toList()
                    if (keys.any { it.toIntOrNull() == null }) throw IOException("Invalid catalogue")
                    keys.sortedBy { it.toInt() }.forEach { out.put(objectBody.getJSONObject(it)) }
                }
            }
        } catch (_: Exception) {
            throw IOException("Unexpected response from Xtream server.")
        }
    }

    private suspend fun getJsonObject(credentials: XtreamCredentials, params: Map<String, String>): JSONObject {
        val body = execute(credentials, params)
        return try {
            JSONObject(body.trim().removePrefix("\uFEFF").trim())
        } catch (_: Exception) {
            throw IOException("Unexpected response from Xtream server.")
        }
    }

    private class ApiHttpError(val code: Int) : IOException("Xtream server returned HTTP $code")
    private data class ApiResponse(val body: String?, val location: String?, val code: Int)

    private suspend fun execute(credentials: XtreamCredentials, params: Map<String, String>): String {
        val base = credentials.serverUrl.trim().trimEnd('/').toHttpUrlOrNullCompat()
            ?: throw IOException("Invalid server URL. Include http:// or https://")
        val routes = ServerCompatibility.apiRoutes(credentials.serverUrl)
        for ((index, route) in routes.withIndex()) {
            val builder = base.newBuilder().addPathSegment(route)
                .addQueryParameter("username", credentials.username)
                .addQueryParameter("password", credentials.password)
            params.forEach { (key, value) -> builder.addQueryParameter(key, value) }
            try {
                var url = builder.build()
                repeat(3) { hop ->
                    val request = Request.Builder().url(url).header("User-Agent", WAJED_USER_AGENT)
                        .header("Accept", "application/json, */*;q=0.8").get().build()
                    val response = apiClient.newCall(request).consumeCancellable { result ->
                        when {
                            result.code in setOf(301, 302, 303, 307, 308) ->
                                ApiResponse(null, result.header("Location"), result.code)
                            !result.isSuccessful -> throw ApiHttpError(result.code)
                            else -> ApiResponse(result.body?.string(), null, result.code)
                        }
                    }
                    if (response.code in setOf(301, 302, 303, 307, 308)) {
                        if (hop == 2) throw IOException("Xtream redirect limit exceeded.")
                        url = ServerCompatibility.safeApiRedirect(url, response.location.orEmpty())
                            ?: throw IOException("Xtream API redirected outside the approved server.")
                    } else {
                        val body = response.body?.takeIf { it.isNotBlank() }
                            ?: throw IOException("Xtream server returned an empty response.")
                        // Only remember an endpoint that returned a JSON payload, never HTML/error pages.
                        val clean = body.trim().removePrefix("\uFEFF").trim()
                        if (clean.startsWith("{") || clean.startsWith("[")) ServerCompatibility.recordApi(credentials.serverUrl, route)
                        return body
                    }
                }
            } catch (failure: ApiHttpError) {
                // A missing endpoint is a compatibility issue; a denied login or rate limit is not.
                if (failure.code !in setOf(404, 405, 410) || index == routes.lastIndex) throw failure
            } catch (failure: java.net.UnknownHostException) {
                throw IOException("Xtream DNS resolution failed.")
            } catch (failure: javax.net.ssl.SSLException) {
                throw IOException("Xtream TLS connection failed.")
            } catch (failure: java.net.SocketTimeoutException) {
                throw IOException("Xtream connection timed out.")
            }
        }
        throw IOException("Xtream API endpoint unavailable.")
    }

    private fun String.toHttpUrlOrNullCompat(): HttpUrl? = this.toHttpUrlOrNull()
}


