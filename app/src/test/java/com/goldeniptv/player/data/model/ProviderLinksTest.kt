package com.goldeniptv.player.data.model

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class ProviderLinksTest {
    @Test fun subdirectoryAndEncodedCredentials() {
        val c = ProviderLinks.credentials("https://example.org:9443/iptv/get.php?username=a%2Bb&password=q%26w&output=hls", "", "")
        assertEquals("https://example.org:9443/iptv", c.serverUrl)
        assertEquals("a+b", c.username)
        assertEquals("q&w", c.password)
        assertEquals("m3u8", c.preferredLiveExtension)
        assertTrue(ProviderLinks.guide(c).contains("/iptv/xmltv.php?"))
    }
    @Test fun preservesExplicitHttpAndNormalizesEndpoints() {
        assertEquals("http://example.org:9090", ProviderLinks.credentials("http://example.org:9090/player_api.php/", "a","b").serverUrl)
        assertEquals("https://example.org", ProviderLinks.credentials("example.org", "a","b").serverUrl)
    }
    @Test fun signedDirectUrlHasPriority() {
        val row = JSONObject().put("direct_source","https://cdn.example.org/a.m3u8?x=5")
        val url = ProviderLinks.direct(row,"https://example.org")
        assertEquals("https://cdn.example.org/a.m3u8?x=5",url)
        assertEquals("m3u8", ProviderLinks.extension(url,"ts"))
    }
    @Test fun boundedSameOriginAlternatives() {
        val item = MediaItem("13","Sport",MediaKind.LIVE,"https://host.test:9000/x/live/u/p/13.ts",sourceKey="https://host.test:9000/x|u")
        assertEquals(listOf("https://host.test:9000/x/live/u/p/13.m3u8","https://host.test:9000/x/live/u/p/13","https://host.test:9000/x/u/p/13"),ProviderLinks.alternatives(item))
        assertTrue(ProviderLinks.alternatives(item.copy(streamUrl=item.streamUrl+"?sig=1")).isEmpty())
        assertTrue(ProviderLinks.alternatives(item.copy(streamUrl=item.streamUrl.replace("host.test","cdn.test"))).isEmpty())
    }
    @Test fun refusesMissingPassword() {
        assertThrows(IllegalArgumentException::class.java) { ProviderLinks.credentials("https://example.org","a","") }
    }
}
