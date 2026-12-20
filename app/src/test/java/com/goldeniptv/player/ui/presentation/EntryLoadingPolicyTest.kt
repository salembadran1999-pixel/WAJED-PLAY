package com.goldeniptv.player.ui.presentation

import org.junit.Assert.assertEquals
import org.junit.Test

class EntryLoadingPolicyTest {
    @Test fun initializationAlwaysHasPriority() {
        assertEquals(EntryLoading.STARTUP, entryLoading(false, false, false))
        assertEquals(EntryLoading.STARTUP, entryLoading(false, false, true))
    }
    @Test fun manualAndRemoteLoginUseASeparateRoute() {
        assertEquals(EntryLoading.CONNECTING, entryLoading(true, false, true))
    }
    @Test fun failureOrIdleShowsLoginAgain() {
        assertEquals(EntryLoading.NONE, entryLoading(true, false, false))
    }
    @Test fun connectedRefreshIsNotMistakenForSignIn() {
        assertEquals(EntryLoading.NONE, entryLoading(true, true, true))
        assertEquals(EntryLoading.NONE, entryLoading(true, true, false))
    }
}
