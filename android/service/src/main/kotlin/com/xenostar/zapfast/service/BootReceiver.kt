package com.xenostar.zapfast.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.xenostar.zapfast.core.bridge.ApplicationScope
import com.xenostar.zapfast.core.data.LinkedStore
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** Starts the connection service after a restart (once unlocked) and after an update, when linked (spec 006). */
@AndroidEntryPoint
class BootReceiver : BroadcastReceiver() {
    @Inject lateinit var linkedStore: LinkedStore

    @Inject @ApplicationScope
    lateinit var appScope: CoroutineScope

    override fun onReceive(context: Context, intent: Intent) {
        val action =
            when (intent.action) {
                Intent.ACTION_BOOT_COMPLETED -> ConnectionServiceStarter.ACTION_BOOT
                Intent.ACTION_MY_PACKAGE_REPLACED -> ConnectionServiceStarter.ACTION_UPDATE
                else -> return
            }
        val reason = ConnectionServiceStarter.reason(action)
        val pending = goAsync()
        appScope.launch {
            try {
                val linked = withTimeoutOrNull(BOOT_READ_TIMEOUT) { linkedStore.isLinked() } ?: false
                if (linked) {
                    Log.i(TAG, "boot: starting the service ($reason)")
                    ConnectionServiceStarter.start(context, action)
                } else {
                    Log.i(TAG, "boot: not linked, nothing to start ($reason)")
                }
            } finally {
                pending.finish()
            }
        }
    }

    private companion object {
        const val TAG = "zapfast"
        val BOOT_READ_TIMEOUT = 5.seconds
    }
}
