package com.xenostar.zapfast.core.data

import androidx.annotation.StringRes
import com.xenostar.zapfast.core.model.CoreState
import com.xenostar.zapfast.core.model.LinkStatus

/**
 * The connection's state in words: the connection notification's titles (spec 006) and the chat list's subtitle
 * (change 015).
 */
enum class ConnectionStatus(@param:StringRes val text: Int) {
    CantConnect(R.string.connection_cant_connect),
    LoggedOut(R.string.connection_logged_out),
    Connected(R.string.connection_connected),
    WaitingForNetwork(R.string.connection_waiting_for_network),
    NotLinked(R.string.connection_not_linked),
    Connecting(R.string.connection_connecting)
}

/** Spec 006's table: the first row that applies sets the words. */
fun connectionStatus(state: CoreState, usable: Boolean): ConnectionStatus {
    val link = (state as? CoreState.Running)?.link
    return when {
        state is CoreState.Failed || link is LinkStatus.Failed -> ConnectionStatus.CantConnect
        link == LinkStatus.LoggedOut -> ConnectionStatus.LoggedOut
        link == LinkStatus.Connected -> ConnectionStatus.Connected
        !usable -> ConnectionStatus.WaitingForNetwork
        link is LinkStatus.Unlinked -> ConnectionStatus.NotLinked
        else -> ConnectionStatus.Connecting
    }
}
