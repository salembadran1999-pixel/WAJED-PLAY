package com.goldeniptv.player.ui.presentation

import org.junit.Assert.*
import org.junit.Test

class LoginLayoutPolicyTest {
    @Test fun bothPagesUseSameCenteredBrandAtLandscapeHeights() {
        for (height in listOf(280f, 300f, 320f, 350f, 380f, 540f, 720f)) {
            val manual = LoginLayoutPolicy.forViewport(800f, height, true, false, false)
            val remote = LoginLayoutPolicy.forViewport(800f, height, false, false, false)
            assertTrue(manual.showBrand)
            assertEquals(manual.brandWidthDp, remote.brandWidthDp, .01f)
            assertEquals(manual.brandHeightDp, remote.brandHeightDp, .01f)
            assertFalse(remote.manualScroll)
            assertFalse(manual.manualScroll)
        }
    }

    @Test fun keyboardReservesEntireAvailableWindowForManualForm() {
        for (height in listOf(320f, 240f, 180f, 100f)) {
            val layout = LoginLayoutPolicy.forViewport(800f, height, true, true, false)
            assertTrue(layout.manualScroll)
            assertFalse(layout.showBrand)
            assertEquals(0f, layout.brandHeightDp, .01f)
            assertFalse(LoginLayoutPolicy.forViewport(800f, height, false, true, false).manualScroll)
        }
    }

    @Test fun closingKeyboardRestoresOriginalBrand() {
        val before = LoginLayoutPolicy.forViewport(800f, 320f, true, false, false)
        val during = LoginLayoutPolicy.forViewport(800f, 140f, true, true, false)
        val after = LoginLayoutPolicy.forViewport(800f, 320f, true, false, false)
        assertFalse(during.showBrand)
        assertEquals(before, after)
    }

    @Test fun qrReservedForLargeTvOnly() {
        assertTrue(LoginLayoutPolicy.forViewport(1280f, 720f, false, false, true).showQr)
        assertFalse(LoginLayoutPolicy.forViewport(1280f, 540f, false, false, true).showQr)
        assertFalse(LoginLayoutPolicy.forViewport(1280f, 720f, true, false, true).showQr)
        assertFalse(LoginLayoutPolicy.forViewport(400f, 800f, false, false, false).showQr)
    }

    @Test fun narrowPortraitPreservesBrandAndRemoteDoesNotScroll() {
        val layout = LoginLayoutPolicy.forViewport(300f, 640f, false, false, false)
        assertTrue(layout.showBrand)
        assertFalse(layout.inlineCodes)
        assertFalse(layout.manualScroll)
    }

    @Test fun tinyWindowOnlyManualCanScroll() {
        assertTrue(LoginLayoutPolicy.forViewport(800f, 190f, true, false, false).manualScroll)
        assertFalse(LoginLayoutPolicy.forViewport(800f, 190f, false, false, false).manualScroll)
    }
}
