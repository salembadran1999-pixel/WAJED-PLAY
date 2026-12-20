package com.goldeniptv.player.ui.presentation

import org.junit.Assert.*
import org.junit.Test

class LiveSessionPolicyTest {
    @Test fun upgradesOpenSavedRemote() = assertEquals(ResumeMode.REMOTE, SessionResumePolicy.choose(null, true, false))
    @Test fun savedManualUsesExistingValidation() = assertEquals(ResumeMode.MANUAL, SessionResumePolicy.choose("manual", true, true))
    @Test fun explicitLogoutDoesNotAutoOpen() = assertEquals(ResumeMode.NONE, SessionResumePolicy.choose("disabled", true, true))
    @Test fun noCredentialsNoAutoOpen() = assertEquals(ResumeMode.NONE, SessionResumePolicy.choose(null, false, false))
    @Test fun missingLastModeDoesNotOpenDifferentAccount() = assertEquals(ResumeMode.NONE, SessionResumePolicy.choose("remote", false, true))
    @Test fun nextAndPreviousWrapWithinQueue() {
        assertEquals(0, LiveChannelPolicy.adjacent(3, 4, 1))
        assertEquals(3, LiveChannelPolicy.adjacent(0, 4, -1))
        assertEquals(2, LiveChannelPolicy.adjacent(1, 4, 1))
        assertEquals(1, LiveChannelPolicy.adjacent(2, 4, -1))
    }
    @Test fun invalidAndSingleChannelDoNotZap() {
        assertNull(LiveChannelPolicy.adjacent(-1, 3, 1))
        assertNull(LiveChannelPolicy.adjacent(0, 1, 1))
        assertNull(LiveChannelPolicy.adjacent(0, 3, 0))
    }
    @Test fun skipHiddenChannelsWithoutRescanningQueue() {
        assertEquals(3, LiveChannelPolicy.nextVisible(0, 5, 1) { it !in setOf(1, 2) })
        assertEquals(3, LiveChannelPolicy.nextVisible(0, 5, -1) { it != 4 })
        assertNull(LiveChannelPolicy.nextVisible(0, 5, 1) { it == 0 })
        assertNull(LiveChannelPolicy.nextVisible(0, 5, 1) { it != 0 })
        var checked = 0
        assertEquals(1, LiveChannelPolicy.nextVisible(0, 100_000, 1) { checked++; true })
        assertEquals(2, checked)
    }
}
