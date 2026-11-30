package com.xenostar.zapfast.core.data

import com.xenostar.zapfast.core.bridge.CoreBridge
import com.xenostar.zapfast.core.model.CoreState
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import uniffi.zapfast_ffi.FfiCommand

/** A scripted core for JVM tests: link states and errors only (change 004). */
class FakeCoreBridge : CoreBridge {
    override val state = MutableStateFlow<CoreState>(CoreState.Stopped)
    override val errors = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val sent = mutableListOf<FfiCommand>()
    var starts = 0

    override fun start() {
        starts++
        if (state.value == CoreState.Stopped) state.value = CoreState.Starting
    }

    override fun send(command: FfiCommand) {
        sent += command
    }

    override fun shutdown(deadlineMs: UInt): Boolean {
        state.value = CoreState.Stopped
        return true
    }
}
