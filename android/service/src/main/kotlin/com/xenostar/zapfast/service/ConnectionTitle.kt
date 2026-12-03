package com.xenostar.zapfast.service

import androidx.annotation.StringRes
import com.xenostar.zapfast.core.model.CoreState
import com.xenostar.zapfast.core.model.LinkStatus

/** The connection notification's titles (spec 006). */
enum class ConnectionTitle(@param:StringRes val text: Int) {
    CantConnect(R.string.title_cant_connect),
    LoggedOut(R.string.title_logged_out),
    Connected(R.string.title_connected),
    WaitingForNetwork(R.string.title_waiting_for_network),
    NotLinked(R.string.title_not_linked),
    Connecting(R.string.title_connecting)
}

/** The spec's table: the first row that applies sets the title. */
fun connectionTitle(state: CoreState, usable: Boolean): ConnectionTitle {
    val link = (state as? CoreState.Running)?.link
    return when {
        state is CoreState.Failed || link is LinkStatus.Failed -> ConnectionTitle.CantConnect
        link == LinkStatus.LoggedOut -> ConnectionTitle.LoggedOut
        link == LinkStatus.Connected -> ConnectionTitle.Connected
        !usable -> ConnectionTitle.WaitingForNetwork
        link is LinkStatus.Unlinked -> ConnectionTitle.NotLinked
        else -> ConnectionTitle.Connecting
    }
}
