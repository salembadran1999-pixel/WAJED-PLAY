package com.goldeniptv.player.data.epg

import com.goldeniptv.player.data.network.WAJED_USER_AGENT
import com.goldeniptv.player.data.model.EpgProgram
import com.goldeniptv.player.data.network.consumeCancellable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.TimeUnit

class XmlTvClient(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .callTimeout(60, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()
) {
    suspend fun load(url: String): List<EpgProgram> = withContext(Dispatchers.IO) {
        val request = Request.Builder().url(url.trim()).header("User-Agent", WAJED_USER_AGENT).get().build()
        client.newCall(request).consumeCancellable { response ->
            if (!response.isSuccessful) throw IOException("EPG server returned HTTP ${response.code}")
            val body = response.body ?: throw IOException("Empty programme guide")
            body.charStream().use { reader -> XmlTvParser.parse(reader) }
        }
    }
}
