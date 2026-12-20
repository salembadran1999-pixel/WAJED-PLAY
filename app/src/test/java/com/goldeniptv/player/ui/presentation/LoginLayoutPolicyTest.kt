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
            assertEquals(manual.headerTopDp, remote.headerTopDp, .01f)
            assertEquals(manual.headerRowDp, remote.headerRowDp, .01f)
            assertEquals(manual.headerGapDp, remote.headerGapDp, .01f)
            assertFalse(remote.scrollEnabled)
            assertFalse(manual.manualScroll)
        }
    }

    @Test fun asymmetricCutoutDoesNotDisplaceTheContentCentre() {
        assertEquals(74, LoginLayoutPolicy.symmetricHorizontalInset(74, 0))
        assertEquals(74, LoginLayoutPolicy.symmetricHorizontalInset(0, 74))
        assertEquals(12, LoginLayoutPolicy.symmetricHorizontalInset(12, 8))
        assertEquals(0, LoginLayoutPolicy.symmetricHorizontalInset(0, 0))
    }

    @Test fun commonHeaderStaysInsideLandscapeViewport() {
        for (height in listOf(280f, 320f, 350f, 440f, 720f)) {
            val layout = LoginLayoutPolicy.forViewport(800f, height, false, false, false)
            val bottomOfHeader = layout.headerTopDp + layout.brandHeightDp + layout.headerRowDp + 2 * layout.headerGapDp
            assertTrue(bottomOfHeader < height)
            // At least the shortest tile or a compact form can remain below the header.
            assertTrue(height - bottomOfHeader >= 100f)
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

    @Test fun inlineFieldsAreStableAcrossImeHeightChanges() {
        for (width in listOf(300f, 420f, 560f, 800f, 1280f)) {
            val closed = LoginLayoutPolicy.forViewport(width, 320f, true, false, false)
            val opened = LoginLayoutPolicy.forViewport(width, 120f, true, true, false)
            assertEquals(closed.inlineCredentials, opened.inlineCredentials)
            assertEquals(closed.panelWidthDp, opened.panelWidthDp, .01f)
        }
        assertTrue(LoginLayoutPolicy.forViewport(1280f, 720f, true, false, true).inlineCredentials)
    }

    @Test fun premiumBrandAndRemoteFitOrdinaryTv() {
        val layout = LoginLayoutPolicy.forViewport(1280f, 720f, false, false, true)
        assertTrue(layout.brandWidthDp >= 200f)
        assertFalse(layout.scrollEnabled)
        assertTrue(layout.panelWidthDp <= 760f)
    }

    @Test fun narrowPortraitPreservesBrandAndRemoteDoesNotScroll() {
        val layout = LoginLayoutPolicy.forViewport(300f, 640f, false, false, false)
        assertTrue(layout.showBrand)
        assertFalse(layout.inlineCredentials)
        assertFalse(layout.manualScroll)
    }

    @Test fun staleImeCannotShrinkRemotePage() {
        val full = LoginLayoutPolicy.availableHeight(320f, 360f, 24f, 290f, false, true)
        assertEquals(320f, full, .01f)
        val remote = LoginLayoutPolicy.forViewport(800f, full, false, true, false)
        assertTrue(remote.showBrand)
        assertFalse(remote.scrollEnabled)
    }

    @Test fun adjustResizeIsNotSubtractedTwice() {
        assertEquals(140f, LoginLayoutPolicy.availableHeight(140f, 360f, 20f, 200f, true, true), .01f)
        assertEquals(140f, LoginLayoutPolicy.availableHeight(320f, 360f, 20f, 200f, true, true), .01f)
        assertEquals(320f, LoginLayoutPolicy.availableHeight(320f, 360f, 20f, 200f, true, false), .01f)
    }

    @Test fun oversizedImeDoesNotCollapseViewport() {
        assertEquals(96f, LoginLayoutPolicy.availableHeight(320f, 360f, 20f, 350f, true, true), .01f)
        assertEquals(60f, LoginLayoutPolicy.availableHeight(60f, 360f, 20f, 350f, true, true), .01f)
    }

    @Test fun tinyWindowProvidesEmergencyScroll() {
        assertTrue(LoginLayoutPolicy.forViewport(800f, 190f, true, false, false).manualScroll)
        val remote = LoginLayoutPolicy.forViewport(800f, 190f, false, false, false)
        assertFalse(remote.manualScroll)
        assertTrue(remote.emergencyScroll)
    }
}
