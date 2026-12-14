package com.xenostar.zapfast.core.data.network

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.util.Log
import androidx.core.content.ContextCompat
import com.xenostar.zapfast.core.bridge.ApplicationScope
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.shareIn

/**
 * Android's default network (spec 006, "A usable network"). It starts with the network present now, so an offline
 * phone reports "not usable" at once, then follows the default-network callbacks. For a new network it waits until
 * both its capabilities and its blocked status are known, so a switch never reads as "no network" in between.
 */
@Singleton
class AndroidNetworkMonitor
@Inject
constructor(
    @param:ApplicationContext private val context: Context,
    @param:ApplicationScope scope: CoroutineScope
) : NetworkMonitor {
    private val connectivity = context.getSystemService(ConnectivityManager::class.java)

    override fun currentSnapshot(): NetworkSnapshot {
        // Null when there is no default network, or when it is blocked for this app.
        val network = connectivity.activeNetwork ?: return NetworkSnapshot(usable = false, handle = null)
        val capabilities = connectivity.getNetworkCapabilities(network)
        return snapshot(capabilities, network, blocked = false)
    }

    private fun snapshot(capabilities: NetworkCapabilities?, network: Network, blocked: Boolean) = NetworkSnapshot(
        usable = capabilities.isUsable() && !blocked,
        handle = network.networkHandle,
        metered = capabilities?.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) == false,
        roaming = capabilities?.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_ROAMING) == false,
        restricted = connectivity.restrictBackgroundStatus ==
            ConnectivityManager.RESTRICT_BACKGROUND_STATUS_ENABLED
    )

    override val network: Flow<NetworkSnapshot> =
        callbackFlow {
            trySend(currentSnapshot())
            val callback =
                object : ConnectivityManager.NetworkCallback() {
                    private var tracked: Network? = null
                    private var capabilities: NetworkCapabilities? = null
                    private var blocked: Boolean? = null

                    override fun onAvailable(network: Network) {
                        tracked = network
                        capabilities = null
                        blocked = null
                    }

                    override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                        if (network != tracked) return
                        capabilities = networkCapabilities
                        sendIfKnown(network)
                    }

                    override fun onBlockedStatusChanged(network: Network, blocked: Boolean) {
                        if (network != tracked) return
                        this.blocked = blocked
                        sendIfKnown(network)
                    }

                    override fun onLost(network: Network) {
                        if (network != tracked) return
                        tracked = null
                        trySend(NetworkSnapshot(usable = false, handle = null))
                    }

                    fun sendIfKnown(network: Network? = tracked) {
                        val isBlocked = blocked
                        val caps = capabilities
                        if (network != null && isBlocked != null && caps != null) {
                            trySend(snapshot(caps, network, isBlocked))
                        }
                    }
                }
            // Data Saver turning on or off for the app changes no capability: Android says so by broadcast.
            val saver =
                object : BroadcastReceiver() {
                    override fun onReceive(context: Context, intent: Intent) {
                        callback.sendIfKnown()
                    }
                }
            connectivity.registerDefaultNetworkCallback(callback)
            ContextCompat.registerReceiver(
                context,
                saver,
                IntentFilter(ConnectivityManager.ACTION_RESTRICT_BACKGROUND_CHANGED),
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            awaitClose {
                connectivity.unregisterNetworkCallback(callback)
                context.unregisterReceiver(saver)
            }
        }
            .distinctUntilChanged()
            .onEach { Log.i(TAG, if (it.usable) "network: usable" else "network: not usable") }
            .shareIn(scope, SharingStarted.WhileSubscribed(0, 0), replay = 1)

    private fun NetworkCapabilities?.isUsable(): Boolean = this != null &&
        hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
        hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)

    private companion object {
        const val TAG = "zapfast"
    }
}
