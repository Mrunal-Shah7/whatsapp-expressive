package com.xenostar.zapfast.core.bridge

import android.util.Log
import com.xenostar.zapfast.core.model.CoreState
import com.xenostar.zapfast.core.model.LinkStatus
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import uniffi.zapfast_ffi.EventSink
import uniffi.zapfast_ffi.FfiCommand
import uniffi.zapfast_ffi.FfiEvent
import uniffi.zapfast_ffi.FfiLinkStatus

/**
 * Starts and stops the core one step at a time on its lifecycle dispatcher, and turns its events into [state] and
 * [errors] (TRD §5.5, §6.3, change 006).
 */
@Singleton
class RealCoreBridge
@Inject
constructor(
    private val launcher: CoreLauncher,
    @param:ApplicationScope private val scope: CoroutineScope
) : CoreBridge {
    private val mutableState = MutableStateFlow<CoreState>(CoreState.Stopped)
    private val mutableErrors = MutableSharedFlow<String>()
    override val state: StateFlow<CoreState> = mutableState.asStateFlow()
    override val errors: SharedFlow<String> = mutableErrors.asSharedFlow()

    /** One start or stop at a time, in call order, on IO worker threads. */
    private val lifecycle = Dispatchers.IO.limitedParallelism(1)

    /** Commands in order, so a slow one never blocks the caller. */
    private val commands = Dispatchers.IO.limitedParallelism(1)

    @Volatile private var core: CoreHandle? = null

    override fun start() {
        scope.launch(lifecycle) {
            if (mutableState.value != CoreState.Stopped) return@launch
            mutableState.value = CoreState.Starting
            try {
                core = launcher.launch(Sink())
            } catch (@Suppress("TooGenericExceptionCaught") error: Throwable) {
                // A library that does not load (UnsatisfiedLinkError) included: the screen shows it, no crash.
                mutableState.value = CoreState.Failed("Could not start the core: ${error.message ?: error}")
            }
        }
    }

    override fun send(command: FfiCommand) {
        val running = core
        if (running == null) {
            scope.launch { mutableErrors.emit("The core is not running") }
            return
        }
        scope.launch(commands) { running.send(command) }
    }

    override suspend fun stop(deadline: Duration): Boolean = withContext(lifecycle) {
        val running = core
        if (running == null) {
            if (mutableState.value is CoreState.Failed) mutableState.value = CoreState.Stopped
            return@withContext true
        }
        val finished = running.shutdown(deadline.inWholeMilliseconds.toUInt())
        if (finished) {
            core = null
            mutableState.value = CoreState.Stopped
        } else {
            mutableState.value = CoreState.Failed(NOT_STOPPED)
        }
        finished
    }

    /** Called on the bridge's event thread, in order; it may block (TRD §5.5). */
    private inner class Sink : EventSink {
        override fun onEvent(event: FfiEvent) {
            try {
                when (event) {
                    is FfiEvent.Link -> mutableState.value = CoreState.Running(event.status.toModel())
                    is FfiEvent.Error -> runBlocking { mutableErrors.emit(event.message) }
                }
            } catch (@Suppress("TooGenericExceptionCaught") error: Throwable) {
                Log.e(TAG, "an event could not be delivered: ${error.javaClass.simpleName}")
            }
        }
    }

    private companion object {
        const val TAG = "zapfast"
        const val NOT_STOPPED = "The core did not stop in time"
    }
}

/** The core's link status as the app's own type. */
internal fun FfiLinkStatus.toModel(): LinkStatus = when (this) {
    FfiLinkStatus.Starting -> LinkStatus.Starting
    is FfiLinkStatus.Unlinked -> LinkStatus.Unlinked(pairCode)
    FfiLinkStatus.Connecting -> LinkStatus.Connecting
    FfiLinkStatus.Connected -> LinkStatus.Connected
    is FfiLinkStatus.Disconnected -> LinkStatus.Disconnected(reason)
    FfiLinkStatus.LoggedOut -> LinkStatus.LoggedOut
    is FfiLinkStatus.Failed -> LinkStatus.Failed(reason)
}
