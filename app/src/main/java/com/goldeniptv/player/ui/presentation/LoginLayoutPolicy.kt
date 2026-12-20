package com.goldeniptv.player.ui.presentation

/** Stable login geometry: width determines field arrangement, never IME height. */
internal data class LoginLayoutPolicy(
    val compact: Boolean,
    val dense: Boolean,
    val inlineCredentials: Boolean,
    val panelWidthDp: Float,
    val brandWidthDp: Float,
    val brandHeightDp: Float,
    val manualScroll: Boolean,
    val emergencyScroll: Boolean
) {
    val showBrand: Boolean get() = brandWidthDp > 0f
    val scrollEnabled: Boolean get() = manualScroll || emergencyScroll

    companion object {
        fun availableHeight(viewport: Float, window: Float, top: Float, ime: Float,
            manual: Boolean, keyboard: Boolean): Float {
            val measured = viewport.coerceAtLeast(0f)
            if (!manual || !keyboard || ime <= 0f) return measured
            return minOf(measured, (window - top - ime).coerceAtLeast(96f))
        }

        fun forViewport(width: Float, height: Float, manual: Boolean, keyboard: Boolean, tv: Boolean): LoginLayoutPolicy {
            val editing = manual && keyboard
            val compact = height < 500f || editing
            val dense = height < 370f
            val panelWidth = if (width < 560f) width else (width * .72f).coerceIn(460f, if (tv) 760f else 660f)
            val inline = panelWidth >= 440f
            // Includes panel padding, title/back row, content rows, action and spacing, using
            // the taller layout in each size class so both entry screens share a brand slot.
            val base = if (dense) 210f else if (compact) 248f else 330f
            val extra = if (inline) 0f else if (dense) 44f else if (compact) 50f else 68f
            val reserved = base + extra
            val available = (height - reserved - 15f).coerceAtLeast(0f)
            val maxBrand = if (compact) 168f else 218f
            val brand = if (editing || available < 34f) 0f
                else ((available - 5f) / .615f).coerceIn(0f, maxBrand).coerceAtMost((panelWidth - 24f).coerceAtLeast(0f))
            return LoginLayoutPolicy(compact, dense, inline, panelWidth, brand,
                if (brand > 0f) brand * .615f + 5f else 0f,
                manual && (editing || height < reserved + 8f),
                !manual && height < reserved + 8f)
        }
    }
}
