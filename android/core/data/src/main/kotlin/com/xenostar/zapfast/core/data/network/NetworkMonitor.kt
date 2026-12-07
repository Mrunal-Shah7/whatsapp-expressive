package com.xenostar.zapfast.core.data.network

import kotlinx.coroutines.flow.Flow

/**
 * Android's default network for the app as ZapFast sees it: usable when it has internet, Android has validated it,
 * and it is not blocked for the app (spec 006, "A usable network"). [handle] tells networks apart.
 */
data class NetworkSnapshot(val usable: Boolean, val handle: Long?)

/** The default network, starting with the one present when collection starts. */
interface NetworkMonitor {
    val network: Flow<NetworkSnapshot>

    /** The default network right now, read without waiting for a callback. */
    fun currentSnapshot(): NetworkSnapshot
}
