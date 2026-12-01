package com.xenostar.zapfast.core.bridge

import com.xenostar.zapfast.core.model.CoreState
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import uniffi.zapfast_ffi.FfiCommand

/**
 * The one owner of the core in the app (TRD §6.3, change 004). `state` keeps the latest state, so a screen that
 * comes back shows it at once; `errors` carries the core's error messages.
 */
interface CoreBridge {
    val state: StateFlow<CoreState>
    val errors: SharedFlow<String>

    /** Starts the core off the main thread; does nothing if it is starting or running. */
    fun start()

    /** Sends a command; when the core is not running, `errors` says so. */
    fun send(command: FfiCommand)

    /** Stops the core; false when it was still busy at the deadline. */
    fun shutdown(deadlineMs: UInt): Boolean
}
