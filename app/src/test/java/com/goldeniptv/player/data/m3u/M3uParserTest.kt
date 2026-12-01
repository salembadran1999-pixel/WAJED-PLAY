package com.goldeniptv.player.data.m3u

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class M3uParserTest {
    @Test
    fun parsesAttributesAndStreamUrl() {
        val source = """#EXTM3U
#EXTINF:-1 tvg-id="news.one" tvg-logo="https://cdn.example/logo.png" group-title="News",News One HD
https://stream.example/live/one.m3u8
"""
        val result = M3uParser.parse(source)
        assertEquals(1, result.size)
        assertEquals("News One HD", result.first().title)
        assertEquals("News", result.first().groupTitle)
        assertEquals("news.one", result.first().tvgId)
        assertTrue(result.first().url.endsWith("one.m3u8"))
    }

    @Test
    fun ignoresCommentsAndHandlesMultipleEntries() {
        val source = """#EXTM3U
#EXTVLCOPT:http-user-agent=Golden
#EXTINF:-1 group-title="Sports",Sports 1
https://stream.example/sports1.ts
#EXTINF:-1 group-title="Movies",Movie One
https://stream.example/movie1.mp4
"""
        val result = M3uParser.parse(source)
        assertEquals(2, result.size)
        assertEquals("Sports 1", result[0].title)
        assertEquals("Movie One", result[1].title)
    }

    @Test
    fun classifiesMoviesAndSeriesFromGroupTitles() {
        val source = """#EXTM3U
#EXTINF:-1 group-title="Movies",Movie One
https://stream.example/movie.mp4
#EXTINF:-1 group-title="Arabic Series",Episode One
https://stream.example/episode.mp4
#EXTINF:-1 group-title="Sports",Sports One
https://stream.example/live.ts
"""
        val entries = M3uParser.parse(source)
        assertEquals(com.goldeniptv.player.data.model.MediaKind.MOVIE, M3uParser.classify(entries[0]))
        assertEquals(com.goldeniptv.player.data.model.MediaKind.SERIES, M3uParser.classify(entries[1]))
        assertEquals(com.goldeniptv.player.data.model.MediaKind.LIVE, M3uParser.classify(entries[2]))
    }

}
