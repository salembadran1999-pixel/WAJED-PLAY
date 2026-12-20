package com.goldeniptv.player.ui.presentation

/** Only dimensions change with the IME; the login form has one permanent centered slot. */
internal data class LoginLayoutPolicy(
    val compact: Boolean,
    val dense: Boolean,
    val inlineCodes: Boolean,
    val brandWidthDp: Float,
    val brandHeightDp: Float,
    val showQr: Boolean,
    val manualScroll: Boolean
) {
    val showBrand: Boolean get() = brandWidthDp > 0f

    companion object {
        fun forViewport(width: Float, height: Float, manual: Boolean, keyboard: Boolean, tv: Boolean): LoginLayoutPolicy {
            val compact = height < 500f || keyboard
            val dense = height < 330f
            val inlineCodes = width >= 320f
            // Reserve the taller of the two forms so tab changes do not move the brand.
            val formBudget = if (!compact) 356f else if (dense) 220f else 242f
            val stackedExtra = if (inlineCodes) 0f else if (dense) 49f else if (compact) 61f else 85f
            val qrSpace = tv && width >= 580f && height >= 650f && !keyboard
            val showQr = !manual && qrSpace
            val reserved = formBudget + stackedExtra + if (qrSpace) 110f else 0f
            val available = (height - reserved - 8f).coerceAtLeast(0f)
            // Lockup height: mark 0.40625w + wordmark w/4.8 + spacing.
            val naturalWidth = if (compact) 136f else 186f
            val brandWidth = if (keyboard || available < 38f) 0f
                else ((available - 8f) / .615f).coerceAtMost(naturalWidth).coerceAtMost((width - 24f).coerceAtLeast(0f))
            return LoginLayoutPolicy(
                compact, dense, inlineCodes, brandWidth,
                if (brandWidth > 0f) brandWidth * .615f + 8f else 0f,
                showQr, manual && (keyboard || height < formBudget + 8f)
            )
        }
    }
}
