package com.xenostar.zapfast.core.bridge

import android.util.Log
import com.xenostar.zapfast.core.model.CodeRefresh
import com.xenostar.zapfast.core.model.CoreState
import com.xenostar.zapfast.core.model.LinkStatus
import com.xenostar.zapfast.core.model.PairingCode
import com.xenostar.zapfast.core.model.PairingQr
import com.xenostar.zapfast.core.model.SyncState
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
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
    private val mutableSync = MutableStateFlow(SyncState())
    private val mutableOwnNumber = MutableStateFlow<String?>(null)
    override val sync: StateFlow<SyncState> = mutableSync.asStateFlow()
    override val ownNumber: StateFlow<String?> = mutableOwnNumber.asStateFlow()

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
            mutableSync.value = SyncState()
            mutableOwnNumber.value = null
            mutableState.value = CoreState.Stopped
        } else {
            mutableState.value = CoreState.Failed(NOT_STOPPED)
        }
        finished
    }

    /**
     * Called on the bridge's event thread, in order; it may block (TRD §5.5). One sink per started core, so what it
     * remembers (the lifetimes, a pending code refresh) starts empty with each core. It never logs an event: the
     * generated UniFFI classes print the QR, the code and the number (change 007).
     */
    private inner class Sink : EventSink {
        private var link: FfiLinkStatus? = null
        private var lifetimes: FfiEvent.PairingLifetimes? = null
        private var refresh: CodeRefresh? = null

        override fun onEvent(event: FfiEvent) {
            try {
                when (event) {
                    is FfiEvent.Link -> {
                        val status = event.status
                        // A refresh holds until a new code shows, or the link leaves `Unlinked`.
                        if (status !is FfiLinkStatus.Unlinked || status.pairCode != null) refresh = null
                        link = status
                        publish()
                    }

                    is FfiEvent.PairingLifetimes -> {
                        lifetimes = event
                        if (link is FfiLinkStatus.Unlinked) publish()
                    }

                    is FfiEvent.PairCodeRefresh -> {
                        refresh = if (event.byHand) CodeRefresh.ByHand else CodeRefresh.Automatic
                        if (link is FfiLinkStatus.Unlinked) publish()
                    }

                    is FfiEvent.Syncing -> mutableSync.value = mutableSync.value.copy(running = event.running)

                    is FfiEvent.SyncProgress ->
                        mutableSync.value =
                            mutableSync.value.copy(percent = event.percent.toInt())

                    is FfiEvent.Account -> mutableOwnNumber.value = event.number

                    is FfiEvent.Error -> runBlocking { mutableErrors.emit(event.message) }
                }
            } catch (@Suppress("TooGenericExceptionCaught") error: Throwable) {
                Log.e(TAG, "an event could not be delivered: ${error.javaClass.simpleName}")
            }
        }

        private fun publish() {
            val status = link ?: return
            mutableState.value = CoreState.Running(status.toModel(lifetimes, refresh))
        }
    }

    private companion object {
        const val TAG = "zapfast"
        const val NOT_STOPPED = "The core did not stop in time"
    }
}

/**
 * The core's link status as the app's own type. An `Unlinked` gets the last lifetimes the core reported, each only
 * where its QR or code is present, and a pending code refresh.
 */
internal fun FfiLinkStatus.toModel(
    lifetimes: FfiEvent.PairingLifetimes? = null,
    refresh: CodeRefresh? = null
): LinkStatus = when (this) {
    FfiLinkStatus.Starting -> LinkStatus.Starting

    is FfiLinkStatus.Unlinked ->
        LinkStatus.Unlinked(
            qr = qr?.let { PairingQr(it, lifetimes?.qrSecs?.toLong()?.seconds) },
            code = pairCode?.let { PairingCode(it, lifetimes?.codeSecs?.toLong()?.seconds) },
            refresh = refresh
        )

    FfiLinkStatus.Connecting -> LinkStatus.Connecting

    FfiLinkStatus.Connected -> LinkStatus.Connected

    is FfiLinkStatus.Disconnected -> LinkStatus.Disconnected(reason)

    FfiLinkStatus.LoggedOut -> LinkStatus.LoggedOut

    is FfiLinkStatus.Failed -> LinkStatus.Failed(reason)
}
