package com.xenostar.zapfast.service

import com.xenostar.zapfast.core.bridge.CoreBridge
import com.xenostar.zapfast.core.data.LinkedStore
import com.xenostar.zapfast.core.data.connectionStatus
import com.xenostar.zapfast.core.data.network.NetworkSnapshot
import com.xenostar.zapfast.core.model.CoreState
import com.xenostar.zapfast.core.model.LinkStatus
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import uniffi.zapfast_ffi.FfiCommand

/** How long ZapFast keeps the core while not linked and off screen (spec 006, "When it runs"). */
val UNLINKED_STOP_DELAY: Duration = 60.seconds

/**
 * The connection service's logic, free of Android (spec 006): starts the core, keeps the notification's title, the
 * linked flag, the network reconnects and the watchdog going, and stops the core 60 s after the screen leaves while
 * not linked. [run] returns the last stop's result: false when the core missed its stop deadline.
 */
class ConnectionController(
    private val bridge: CoreBridge,
    private val linked: LinkedStore,
    private val network: Flow<NetworkSnapshot>,
    private val visible: StateFlow<Boolean>,
    private val notifier: ConnectionNotifier,
    private val log: (String) -> Unit
) {
    private val failure = LoggedFailure()

    suspend fun run(): Boolean {
        if (!linked.isLinked() && !visible.value) {
            log("service: not linked and not on screen, stopping")
            return true
        }
        while (true) {
            bridge.start()
            runUntilStopAsked()
            val finished = bridge.stop()
            failure.clearFailure()
            log(if (finished) "service: core stopped" else "service: the core did not stop in time")
            if (!finished || !(linked.isLinked() || visible.value)) return finished
            log("service: screen came back, starting again")
        }
    }

    private suspend fun runUntilStopAsked() = coroutineScope {
        val stop = CompletableDeferred<Unit>()
        val jobs =
            listOf(
                launch {
                    combine(bridge.state, network) { state, net -> connectionStatus(state, net.usable) }
                        .distinctUntilChanged()
                        .collect(notifier::showTitle)
                },
                launch {
                    bridge.state.collect { state ->
                        when ((state as? CoreState.Running)?.link) {
                            LinkStatus.Connected -> linked.setLinked(true)
                            is LinkStatus.Unlinked, LinkStatus.LoggedOut -> linked.setLinked(false)
                            else -> Unit
                        }
                    }
                },
                launch { networkReconnects(network).collect { why -> reconnect(why) } },
                launch {
                    runWatchdog(
                        bridge.state,
                        network,
                        reconnect = { attempt -> reconnect("watchdog forced reconnect $attempt") },
                        failure = failure
                    )
                },
                launch {
                    combine(linked.linked, visible) { isLinked, isVisible -> !isLinked && !isVisible }
                        .distinctUntilChanged()
                        .collectLatest { idle ->
                            if (idle) {
                                delay(UNLINKED_STOP_DELAY)
                                log("service: not linked and off screen for 60 s, stopping")
                                stop.complete(Unit)
                            }
                        }
                }
            )
        stop.await()
        jobs.forEach { it.cancel() }
    }

    private fun reconnect(why: String) {
        if (!bridge.state.value.acceptsReconnect()) return
        bridge.send(FfiCommand.Reconnect)
        log("reconnect: $why")
    }

    /**
     * Posts and clears through [notifier], logging each show, and a clear only after a show. The watchdog shows it at
     * most once per down period, so a show after a reset and three new failures posts again.
     */
    private inner class LoggedFailure : FailureNotifier {
        private var shown = false

        override fun showFailure() {
            shown = true
            notifier.showFailure()
            log("watchdog: failure notification shown")
        }

        override fun clearFailure() {
            if (!shown) return
            shown = false
            notifier.clearFailure()
            log("watchdog: failure notification cleared")
        }
    }
}
