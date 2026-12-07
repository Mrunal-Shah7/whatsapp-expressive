package com.xenostar.zapfast.service

import com.xenostar.zapfast.core.data.network.NetworkSnapshot
import com.xenostar.zapfast.core.model.CoreState
import com.xenostar.zapfast.core.model.LinkStatus
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged

const val WATCHDOG_TRIES = 3
val WATCHDOG_STEP: Duration = 2.minutes

/** What the watchdog acts on: whether the link is down with a usable network, connected, and on which network. */
private data class WatchPhase(val down: Boolean, val connected: Boolean, val handle: Long?)

/**
 * The watchdog (spec 006): after 2 minutes down with a usable network, a forced reconnect, again at 4 and 6; if not
 * connected 2 minutes after the third, the failure notification, then nothing more until `Connected` or a network
 * change. Any change of phase resets it. Timers count only while the phone is awake.
 */
suspend fun runWatchdog(
    state: Flow<CoreState>,
    network: Flow<NetworkSnapshot>,
    reconnect: (attempt: Int) -> Unit,
    failure: FailureNotifier
) {
    combine(state, network) { core, net ->
        val link = (core as? CoreState.Running)?.link
        WatchPhase(
            down = net.usable && (link == LinkStatus.Connecting || link is LinkStatus.Disconnected),
            connected = link == LinkStatus.Connected,
            handle = net.handle
        )
    }
        .distinctUntilChanged()
        .collectLatest { phase ->
            if (phase.connected) failure.clearFailure()
            if (!phase.down) return@collectLatest
            repeat(WATCHDOG_TRIES) { attempt ->
                delay(WATCHDOG_STEP)
                reconnect(attempt + 1)
            }
            delay(WATCHDOG_STEP)
            failure.showFailure()
            awaitCancellation()
        }
}
