package com.goldeniptv.player.ui.presentation

/** Entry selection is separate from authentication and saved-list restoration. */
internal enum class LoginRoute {
    CHOICE, MANUAL, REMOTE;

    fun shouldWatchPairing(startupReady: Boolean, connected: Boolean, remoteSession: Boolean, picking: Boolean): Boolean =
        startupReady && if (connected) remoteSession else this != MANUAL && !picking
}
