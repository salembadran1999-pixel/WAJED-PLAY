package com.goldeniptv.player.ui.screens

import com.goldeniptv.player.data.model.EpgProgram
import com.goldeniptv.player.data.model.MediaItem
import com.goldeniptv.player.data.model.MediaKind
import org.junit.Assert.*
import org.junit.Test

class LiveQuickMenuPolicyTest {
    private val a = MediaItem("1", "One", MediaKind.LIVE, sourceKey = "a")
    private val b = MediaItem("2", "Two", MediaKind.LIVE, sourceKey = "a")

    @Test fun numbersAreOneBasedWithinVisiblePackage() {
        val queue = listOf(a, b)
        assertEquals(a, numberedLiveChannel(queue, "1"))
        assertEquals(b, numberedLiveChannel(queue, "2"))
        for (digits in listOf("", "0", "3", "-1", "abc", "999999999999")) {
            assertNull(numberedLiveChannel(queue, digits))
        }
    }

    @Test fun sameChannelChecksSourceAndKindButNotResolvedUrl() {
        assertTrue(sameLiveChannel(a, a.copy(streamUrl = "https://test.invalid/live")))
        assertFalse(sameLiveChannel(a, a.copy(sourceKey = "b")))
        assertFalse(sameLiveChannel(a, a.copy(kind = MediaKind.MOVIE)))
        assertFalse(sameLiveChannel(a, b))
    }

    @Test fun currentAndNextUseTimeBounds() {
        val first = EpgProgram("1", "A", "", 100, 200)
        val second = EpgProgram("1", "B", "", 200, 300)
        assertEquals(first to second, currentAndNextProgram(listOf(first, second), 150))
        assertEquals(second to null, currentAndNextProgram(listOf(first, second), 200))
        assertEquals(null to first, currentAndNextProgram(listOf(first, second), 99))
        assertEquals(null to null, currentAndNextProgram(listOf(first, second), 300))
    }
}
