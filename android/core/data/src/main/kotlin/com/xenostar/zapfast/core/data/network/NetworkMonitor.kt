package com.xenostar.zapfast.core.data.network

import kotlinx.coroutines.flow.Flow

/**
 * Android's default network for the app as ZapFast sees it: usable when it has internet, Android has validated it,
 * and it is not blocked for the app (spec 006, "A usable network"). [handle] tells networks apart. [metered],
 * [roaming] and [restricted] (Data Saver on for this app) decide automatic downloads (change 019).
 */
data class NetworkSnapshot(
    val usable: Boolean,
    val handle: Long?,
    val metered: Boolean = false,
    val roaming: Boolean = false,
    val restricted: Boolean = false
)

/** What automatic downloads may use (spec 019, "Automatic downloads"), from the most to the least restrictive. */
enum class NetworkKind { None, Roaming, Restricted, Metered, Unmetered }

val NetworkSnapshot.kind: NetworkKind
    get() = when {
        !usable -> NetworkKind.None
        roaming -> NetworkKind.Roaming
        restricted -> NetworkKind.Restricted
        metered -> NetworkKind.Metered
        else -> NetworkKind.Unmetered
    }

/** The default network, starting with the one present when collection starts. */
interface NetworkMonitor {
    val network: Flow<NetworkSnapshot>

    /** The default network right now, read without waiting for a callback. */
    fun currentSnapshot(): NetworkSnapshot
}
