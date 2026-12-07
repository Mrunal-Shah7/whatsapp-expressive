package com.xenostar.zapfast.core.model

/** The core's state as the app sees it (change 004): before start, starting, running with a link status, or failed. */
sealed interface CoreState {
    data object Stopped : CoreState

    data object Starting : CoreState

    data class Running(val link: LinkStatus) : CoreState

    data class Failed(val reason: String) : CoreState
}

/**
 * The core's link to the phone. `Unlinked` carries the QR and the pairing code shown, with their lifetimes, and a
 * pending code refresh (change 007); the typed number stays in the core.
 */
sealed interface LinkStatus {
    data object Starting : LinkStatus

    data class Unlinked(
        val qr: PairingQr? = null,
        val code: PairingCode? = null,
        val refresh: CodeRefresh? = null
    ) : LinkStatus

    data object Connecting : LinkStatus

    data object Connected : LinkStatus

    data class Disconnected(val reason: String) : LinkStatus

    data object LoggedOut : LinkStatus

    data class Failed(val reason: String) : LinkStatus
}
