package com.xenostar.zapfast.core.data

import com.xenostar.zapfast.core.bridge.ApplicationScope
import com.xenostar.zapfast.core.bridge.CoreBridge
import com.xenostar.zapfast.core.data.network.NetworkMonitor
import com.xenostar.zapfast.core.model.CoreState
import com.xenostar.zapfast.core.model.SyncState
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import uniffi.zapfast_ffi.FfiCommand

/**
 * The core's state and link commands, in the app's own types (TRD §6.2). Only the connection service starts the
 * core (change 006).
 */
interface LinkRepository {
    val state: StateFlow<CoreState>
    val errors: SharedFlow<String>

    /** The history sync's state (change 007). */
    val sync: StateFlow<SyncState>

    /** The linked account's number, digits only, once known. Shown on screen only; never logged or stored. */
    val ownNumber: StateFlow<String?>

    /** Whether Android's default network is usable (spec 006, "A usable network"). */
    val usableNetwork: StateFlow<Boolean>

    /** Asks the core for a pairing code for [digits] (country code first). */
    fun requestPairingCode(digits: String)
}

@Singleton
class DefaultLinkRepository
@Inject
constructor(
    private val bridge: CoreBridge,
    monitor: NetworkMonitor,
    @ApplicationScope scope: CoroutineScope
) : LinkRepository {
    override val state: StateFlow<CoreState> = bridge.state
    override val errors: SharedFlow<String> = bridge.errors
    override val sync: StateFlow<SyncState> = bridge.sync
    override val ownNumber: StateFlow<String?> = bridge.ownNumber
    override val usableNetwork: StateFlow<Boolean> =
        monitor.network
            .map { it.usable }
            .stateIn(scope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), monitor.currentSnapshot().usable)

    override fun requestPairingCode(digits: String) = bridge.send(FfiCommand.PairWithPhone(digits))

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
