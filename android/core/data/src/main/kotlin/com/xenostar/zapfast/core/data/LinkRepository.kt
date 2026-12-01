package com.xenostar.zapfast.core.data

import com.xenostar.zapfast.core.bridge.CoreBridge
import com.xenostar.zapfast.core.model.CoreState
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import uniffi.zapfast_ffi.FfiCommand

/** The core's state and link commands, in the app's own types (TRD §6.2). */
interface LinkRepository {
    val state: StateFlow<CoreState>
    val errors: SharedFlow<String>

    /** Starts the core if it is not starting or running; returns at once. */
    fun start()

    /** Asks the core for a pairing code for [digits] (country code first). */
    fun requestPairingCode(digits: String)
}

@Singleton
class DefaultLinkRepository
@Inject
constructor(private val bridge: CoreBridge) : LinkRepository {
    override val state: StateFlow<CoreState> = bridge.state
    override val errors: SharedFlow<String> = bridge.errors

    override fun start() = bridge.start()

    override fun requestPairingCode(digits: String) = bridge.send(FfiCommand.PairWithPhone(digits))
}
