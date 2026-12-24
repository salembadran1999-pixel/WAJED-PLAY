package com.goldeniptv.player.notifications

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PanelServiceStatusTest {
    @Test fun monotonicCountdownNeverNegative() {
        val status=PanelServiceStatus("maintenance","",900_000L,1000L)
        assertTrue(status.active)
        assertEquals(900L,status.remainingSeconds(1000L))
        assertEquals(899L,status.remainingSeconds(2000L))
        assertEquals(1L,status.remainingSeconds(900_999L))
        assertEquals(0L,status.remainingSeconds(901_000L))
        assertEquals(0L,status.remainingSeconds(999_000L))
        assertTrue("Zero alone must not unlock before the server responds",status.active)
    }
    @Test fun normalStateIsNotActive() {
        assertFalse(PanelServiceStatus("normal","",0L,0L).active)
    }
}
