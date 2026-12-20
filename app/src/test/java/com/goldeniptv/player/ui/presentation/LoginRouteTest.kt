package com.goldeniptv.player.ui.presentation

import org.junit.Assert.*
import org.junit.Test

class LoginRouteTest {
    @Test fun choiceAndRemoteWatchForDeliveryWithoutSelectingAForm() {
        assertTrue(LoginRoute.CHOICE.shouldWatchPairing(true, false, false, false))
        assertTrue(LoginRoute.REMOTE.shouldWatchPairing(true, false, false, false))
        assertFalse(LoginRoute.MANUAL.shouldWatchPairing(true, false, false, false))
    }

    @Test fun doNotWatchDuringStartupOrProfileSelection() {
        for (route in LoginRoute.values()) {
            assertFalse(route.shouldWatchPairing(false, false, false, false))
            assertFalse(route.shouldWatchPairing(true, false, false, true))
        }
    }

    @Test fun connectedRemoteSessionsKeepWatchingIndependentlyOfLoginRoute() {
        for (route in LoginRoute.values()) {
            assertTrue(route.shouldWatchPairing(true, true, true, false))
            assertFalse(route.shouldWatchPairing(true, true, false, false))
        }
    }
}
