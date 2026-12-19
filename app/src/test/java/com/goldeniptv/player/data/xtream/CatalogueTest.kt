package com.goldeniptv.player.data.xtream

import com.goldeniptv.player.data.model.MediaKind
import com.goldeniptv.player.data.model.XtreamCredentials
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.*
import org.junit.Test
import java.io.IOException

class CatalogueTest {
    private val source = XtreamCredentials("https://example.invalid", "viewer", "demo")
    private fun api(failed: Set<String>) = XtreamApi(OkHttpClient.Builder().addInterceptor { chain ->
        val request = chain.request()
        val action = request.url.queryParameter("action")
        val response = when (action) {
            "get_series_info" -> """{"episodes":{"2":[{"id":"30","episode_num":1}],"1":[{"id":"20","episode_num":10},{"id":"10","episode_num":2}]}}"""
            "get_live_streams", "get_vod_streams" -> """[{"stream_id":"1","name":"Sample"}]"""
            "get_series" -> """[{"series_id":"2","name":"Test"}]"""
            else -> "[]"
        }
        Response.Builder().request(request).protocol(Protocol.HTTP_1_1)
            .code(if (action in failed) 503 else 200).message("fixture")
            .body(response.toResponseBody()).build()
    }.build())

    @Test fun ordersEpisodesNumericallyAcrossSeasons() = runBlocking {
        assertEquals(listOf("10", "20", "30"), api(emptySet()).loadSeriesEpisodes(source, "2").map { it.id })
    }

    @Test fun healthySectionsRemainAvailable() = runBlocking {
        var missing = emptyList<MediaKind>()
        val items = api(setOf("get_vod_streams")).loadLibrary(source, true) { missing = it }
        assertEquals(listOf(MediaKind.MOVIE), missing)
        assertEquals(listOf(MediaKind.LIVE, MediaKind.SERIES), items.map { it.kind })
    }

    @Test fun failedCategoriesCannotExposeUnclassifiedItems() = runBlocking {
        val items = api(setOf("get_live_categories")).loadLibrary(source, true)
        assertFalse(items.any { it.kind == MediaKind.LIVE })
        assertEquals(2, items.size)
    }

    @Test fun refreshRejectsIncompleteReplacement() {
        assertThrows(IOException::class.java) {
            runBlocking { api(setOf("get_series")).loadLibrary(source) }
        }
    }

    @Test fun totalFailurePropagatesToHostSelection() {
        assertThrows(IOException::class.java) {
            runBlocking { api(setOf("get_live_streams","get_vod_streams","get_series")).loadLibrary(source, true) }
        }
    }
}
