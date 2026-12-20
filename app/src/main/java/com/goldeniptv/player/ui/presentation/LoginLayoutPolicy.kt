package com.goldeniptv.player.ui.presentation

/** Geometry only: both tabs always use one centered, vertically stacked form. */
internal data class LoginLayoutPolicy(
    val compact: Boolean,
    val dense: Boolean,
    val inlineCodes: Boolean,
    val brandWidthDp: Float,
    val brandHeightDp: Float,
    val showQr: Boolean,
    val manualScroll: Boolean,
    val emergencyScroll: Boolean
) {
    val showBrand: Boolean get() = brandWidthDp > 0f
    val scrollEnabled: Boolean get() = manualScroll || emergencyScroll

    companion object {
        /**
         * Full-window IME geometry and measured viewport use the same dp units.
         * Remote ignores IME entirely. Manual uses the smaller of the measured
         * viewport and the visible area, rather than subtracting from both.
         */
        fun availableHeight(viewport: Float, window: Float, top: Float, ime: Float,
            manual: Boolean, keyboard: Boolean): Float {
            val measured = viewport.coerceAtLeast(0f)
            if (!manual || !keyboard || ime <= 0f) return measured
            val visible = (window - top - ime).coerceAtLeast(96f)
            return minOf(measured, visible)
        }

        fun forViewport(width: Float, height: Float, manual: Boolean, keyboard: Boolean, tv: Boolean): LoginLayoutPolicy {
            val editing = manual && keyboard
            val compact = height < 500f || editing
            val dense = height < 330f
            val inlineCodes = width >= 320f
            val formBudget = if (!compact) 356f else if (dense) 220f else 242f
            val stackedExtra = if (inlineCodes) 0f else if (dense) 49f else if (compact) 61f else 85f
            val qrSpace = tv && width >= 580f && height >= 650f && !editing
            val showQr = !manual && qrSpace
            val reserved = formBudget + stackedExtra + if (qrSpace) 110f else 0f
            val available = (height - reserved - 8f).coerceAtLeast(0f)
            val naturalWidth = if (compact) 136f else 186f
            val brandWidth = if (editing || available < 38f) 0f
                else ((available - 8f) / .615f).coerceAtMost(naturalWidth).coerceAtMost((width - 24f).coerceAtLeast(0f))
            return LoginLayoutPolicy(
                compact, dense, inlineCodes, brandWidth,
                if (brandWidth > 0f) brandWidth * .615f + 8f else 0f,
                showQr, manual && (editing || height < formBudget + 8f),
                !manual && height < reserved + 8f
            )
        }
    }
}
