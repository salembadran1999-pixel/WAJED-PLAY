package com.goldeniptv.player.ui.presentation

/** Layout selection in dp, shared by phone and TV. The remote form has no scroll container. */
internal data class LoginLayoutPolicy(
    val compact: Boolean,
    val sideBrand: Boolean,
    val showBrand: Boolean,
    val showQr: Boolean,
    val manualScroll: Boolean
) {
    companion object {
        fun forViewport(width: Float, height: Float, manual: Boolean, keyboard: Boolean, tv: Boolean): LoginLayoutPolicy {
            val compact = height < 500f
            val sideBrand = width >= 580f && height < 360f && height >= 250f && !keyboard
            // Stacked credentials on narrow phones consume one additional code-card row.
            val narrowRemote = !manual && width < 364f
            val minimumStacked = if (narrowRemote) 410f else 350f
            return LoginLayoutPolicy(
                compact = compact,
                sideBrand = sideBrand,
                showBrand = !keyboard && (sideBrand || height >= minimumStacked),
                showQr = !manual && tv && width >= 580f && height >= 620f && !keyboard,
                manualScroll = manual && (keyboard || height < 272f)
            )
        }
    }
}
