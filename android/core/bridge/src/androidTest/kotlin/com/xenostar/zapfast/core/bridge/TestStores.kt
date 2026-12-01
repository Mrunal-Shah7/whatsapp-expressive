package com.xenostar.zapfast.core.bridge

import android.content.Context
import android.net.ConnectivityManager
import java.io.File
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertNull
import uniffi.zapfast_ffi.EventSink
import uniffi.zapfast_ffi.FfiEvent
import uniffi.zapfast_ffi.FfiLinkStatus
import uniffi.zapfast_ffi.SecretStore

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

/** A test key store keeping secrets as plain files in a temporary folder. Never used by the app. */
class TempFileSecretStore(private val dir: File) : SecretStore {
    override fun get(service: String, user: String): ByteArray? = file(service, user).takeIf { it.isFile }?.readBytes()

    override fun set(service: String, user: String, secret: ByteArray) {
        dir.mkdirs()
        file(service, user).writeBytes(secret)
    }

    override fun delete(service: String, user: String) {
        file(service, user).delete()
    }

    private fun file(service: String, user: String) = File(dir, "$service-$user")
}

/** A key store that has lost every key: `get` finds nothing, and every write is recorded. */
class RecordingSecretStore : SecretStore {
    val writes = mutableListOf<String>()

    override fun get(service: String, user: String): ByteArray? = null

    override fun set(service: String, user: String, secret: ByteArray) {
        synchronized(writes) { writes += "set" }
    }

    override fun delete(service: String, user: String) {
        synchronized(writes) { writes += "delete" }
    }
}

/** Collects the core's events for a test. */
class CollectingSink : EventSink {
    private val events = LinkedBlockingQueue<FfiEvent>()

    override fun onEvent(event: FfiEvent) {
        events.put(event)
    }

    /** Waits up to [seconds] for a link status matching [wanted]; fails on any link `Failed` unless wanted. */
    fun awaitLink(seconds: Long, wanted: (FfiLinkStatus) -> Boolean): FfiLinkStatus {
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(seconds)
        while (true) {
            val left = deadline - System.nanoTime()
            check(left > 0) { "no matching link status within $seconds s" }
            val status = (events.poll(left, TimeUnit.NANOSECONDS) as? FfiEvent.Link)?.status
            if (status != null) {
                if (wanted(status)) return status
                check(status !is FfiLinkStatus.Failed) { "the core failed: $status" }
            }
        }
    }
}
