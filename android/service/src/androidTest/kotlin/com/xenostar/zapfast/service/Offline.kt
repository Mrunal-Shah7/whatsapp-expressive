package com.xenostar.zapfast.service

import android.content.Context
import android.net.ConnectivityManager
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertNull

// A copy of core:bridge's androidTest helper: core:testing carries Robolectric and Compose test libraries (change
// 005), which do not belong in an instrumented test APK (change 006).

/**
 * Fails the test unless the device has no active network, waiting up to [seconds] for the radio to go down after
 * airplane mode is switched on. Every test that starts the real core calls it first, so no test can reach WhatsApp
 * from CI or from a phone attached by mistake (TRD §10).
 */
fun assertOffline(context: Context, seconds: Long = 15) {
    val connectivity = context.getSystemService(ConnectivityManager::class.java)
    val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(seconds)
    while (connectivity.activeNetwork != null && System.nanoTime() < deadline) {
        Thread.sleep(POLL_MS)
    }
    assertNull("networking must be off (airplane mode) so nothing reaches WhatsApp", connectivity.activeNetwork)
}

private const val POLL_MS = 250L
