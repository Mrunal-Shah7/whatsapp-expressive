package com.xenostar.zapfast.core.model

/** The core's state as the app sees it (change 004): before start, starting, running with a link status, or failed. */
sealed interface CoreState {
    data object Stopped : CoreState

    data object Starting : CoreState

    data class Running(val link: LinkStatus) : CoreState

    data class Failed(val reason: String) : CoreState
}

/** The core's link to the phone. `Unlinked` carries only the pairing code; the QR and the number stay in the core. */
sealed interface LinkStatus {
    data object Starting : LinkStatus

    data class Unlinked(val pairCode: String?) : LinkStatus

    data object Connecting : LinkStatus

    data object Connected : LinkStatus

    data class Disconnected(val reason: String) : LinkStatus

    data object LoggedOut : LinkStatus

    data class Failed(val reason: String) : LinkStatus
}
