package com.goldeniptv.player.ui.presentation

import org.junit.Assert.*
import org.junit.Test

class LoginLayoutPolicyTest {
    @Test fun shortLandscapeUsesSideLogoAndNoRemoteScroll() {
        for (height in listOf(280f, 320f, 350f)) {
            val layout = LoginLayoutPolicy.forViewport(800f, height, false, false, false)
            assertTrue(layout.compact)
            assertTrue(layout.sideBrand)
            assertTrue(layout.showBrand)
            assertFalse(layout.manualScroll)
            assertFalse(layout.showQr)
        }
    }

    @Test fun ordinaryLandscapeUsesCenteredStack() {
        val layout = LoginLayoutPolicy.forViewport(800f, 380f, true, false, false)
        assertTrue(layout.showBrand)
        assertFalse(layout.sideBrand)
        assertFalse(layout.manualScroll)
    }

    @Test fun keyboardOnlyAllowsManualScrolling() {
        val layout = LoginLayoutPolicy.forViewport(800f, 180f, true, true, false)
        assertTrue(layout.manualScroll)
        assertFalse(layout.showBrand)
        assertFalse(LoginLayoutPolicy.forViewport(800f, 180f, false, true, false).manualScroll)
    }

    @Test fun qrReservedForLargeTvOnly() {
        assertTrue(LoginLayoutPolicy.forViewport(1280f, 720f, false, false, true).showQr)
        assertFalse(LoginLayoutPolicy.forViewport(1280f, 540f, false, false, true).showQr)
        assertFalse(LoginLayoutPolicy.forViewport(1280f, 720f, true, false, true).showQr)
        assertFalse(LoginLayoutPolicy.forViewport(400f, 800f, false, false, false).showQr)
    }

    @Test fun portraitPreservesFullBrandAndNoRemoteScroll() {
        val layout = LoginLayoutPolicy.forViewport(320f, 640f, false, false, false)
        assertTrue(layout.showBrand)
        assertFalse(layout.sideBrand)
        assertFalse(layout.manualScroll)
    }
}
