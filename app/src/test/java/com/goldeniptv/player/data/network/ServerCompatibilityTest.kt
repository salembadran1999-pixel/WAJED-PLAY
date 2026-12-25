package com.goldeniptv.player.data.network

import com.goldeniptv.player.data.model.MediaItem
import com.goldeniptv.player.data.model.MediaKind
import com.goldeniptv.player.data.model.ProviderLinks
import com.goldeniptv.player.data.model.XtreamCredentials
import com.goldeniptv.player.data.xtream.XtreamApi
import kotlinx.coroutines.runBlocking
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.io.IOException

class ServerCompatibilityTest {
    @Test fun redirectBoundaries() {
        val url = "http://example.test/iptv/player_api.php?username=u&password=p".toHttpUrl()
        assertEquals("https://example.test/iptv/player_api.php?username=u&password=p",
            ServerCompatibility.safeApiRedirect(url, "https://example.test/iptv/player_api.php").toString())
        assertNull(ServerCompatibility.safeApiRedirect(url,"https://other.test/player_api.php"))
        assertNull(ServerCompatibility.safeApiRedirect("https://example.test/".toHttpUrl(),"http://example.test/"))
        assertNull(ServerCompatibility.safeApiRedirect(url,"http://example.test:8080/"))
    }
    @Test fun oldLiveStylesAndSignedLinks() {
        val c = XtreamCredentials("https://legacy.test/iptv","u+1","p&2")
        ServerCompatibility.configure(c.serverUrl, JSONObject().put("live_style","legacy_extension").put("live_extension","m3u8"))
        val url = ProviderLinks.liveUrl(c,"12","m3u8")
        assertEquals(listOf("iptv","u+1","p&2","12.m3u8"),url.toHttpUrl().pathSegments)
        val item = MediaItem("12","Demo",MediaKind.LIVE,"https://legacy.test/iptv/live/u+1/p&2/12.ts",sourceKey="${c.serverUrl}|u+1")
        assertEquals(url,ProviderLinks.preferred(item).streamUrl)
        val signed = item.copy(streamUrl=item.streamUrl+"?token=abc")
        assertEquals(signed,ProviderLinks.preferred(signed))
        assertTrue(ProviderLinks.alternatives(signed).isEmpty())
    }
    @Test fun missingEndpointFallbackAndNoRetryOnDeniedAuth() = runBlocking {
        val seen = mutableListOf<String>()
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            val req=chain.request();seen+=req.url.encodedPath
            val code=if(req.url.host=="denied.test")403 else if(req.url.encodedPath.endsWith("player_api.php"))404 else 200
            Response.Builder().request(req).protocol(Protocol.HTTP_1_1).code(code).message("fixture")
                .body("""{"user_info":{"auth":1,"status":"Active"}}""".toResponseBody()).build()
        }.build()
        val api=XtreamApi(client)
        val c=XtreamCredentials("https://fallback.test","u","p")
        assertEquals("Active",api.authenticate(c).status)
        assertEquals(listOf("/player_api.php","/panel_api.php"),seen)
        seen.clear()
        assertEquals("Active",api.authenticate(c).status)
        assertEquals(listOf("/panel_api.php"),seen)
        seen.clear()
        try { api.authenticate(c.copy(serverUrl="https://denied.test")); fail("Accepted denied account") }
        catch (_:IOException) {}
        assertEquals(listOf("/player_api.php"),seen)
    }
    @Test fun movieFallbackDoesNotInventExtensionOrAlterSignedUrl() {
        val item=MediaItem("12","Demo",MediaKind.MOVIE,"https://vod.test/movie/u/p/12.mkv",sourceKey="https://vod.test|u")
        assertEquals(listOf("https://vod.test/movie/u/p/12"),ProviderLinks.alternatives(item))
        assertTrue(ProviderLinks.alternatives(item.copy(streamUrl=item.streamUrl+"?sig=foo")).isEmpty())
    }
}
