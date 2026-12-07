package com.xenostar.zapfast.service

import com.xenostar.zapfast.core.data.network.NetworkSnapshot
import com.xenostar.zapfast.core.model.CoreState
import com.xenostar.zapfast.core.model.LinkStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/**
 * The reconnects a network change asks for (spec 006, "Reconnect on network change"), each with its reason. The
 * first snapshot is the starting point and asks for nothing; then a usable network after none is "network
 * appeared", and a different usable network is "network changed". Changes on the same network ask for nothing.
 */
fun networkReconnects(network: Flow<NetworkSnapshot>): Flow<String> = flow {
    var previous: NetworkSnapshot? = null
    network.collect { current ->
        val before = previous
        previous = current
        when {
            before == null -> Unit
            !before.usable && current.usable -> emit(NETWORK_APPEARED)
            before.usable && current.usable && before.handle != current.handle -> emit(NETWORK_CHANGED)
        }
    }
}

/** Whether ZapFast may send `Reconnect` now: never in `Starting`, `Failed` or `LoggedOut`, or before the core runs. */
fun CoreState.acceptsReconnect(): Boolean = when ((this as? CoreState.Running)?.link) {
    LinkStatus.Connecting, LinkStatus.Connected, is LinkStatus.Disconnected, is LinkStatus.Unlinked -> true
    else -> false
}

const val NETWORK_APPEARED = "network appeared"
const val NETWORK_CHANGED = "network changed"
