package com.xenostar.zapfast.core.bridge

import android.net.ConnectivityManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import uniffi.zapfast_ffi.CoreConfig
import uniffi.zapfast_ffi.FfiLinkStatus
import uniffi.zapfast_ffi.LogLevel
import uniffi.zapfast_ffi.ZapCore

/** The real library, offline: it starts, reports a link status and shuts down (TRD §10, spec 004 AC-4). */
@RunWith(AndroidJUnit4::class)
class SmokeTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var root: File

    @Before
    fun folders() {
        root = File(context.cacheDir, "smoke-${System.nanoTime()}").apply { mkdirs() }
    }

    @After
    fun cleanUp() {
        root.deleteRecursively()
    }

    @Test
    fun theRealCoreStartsOfflineReportsConnectingAndShutsDown() {
        val connectivity = context.getSystemService(ConnectivityManager::class.java)
        assertNull("networking must be off (airplane mode) so nothing reaches WhatsApp", connectivity.activeNetwork)

        val sink = CollectingSink()
        val core =
            ZapCore.start(
                CoreConfig(File(root, "files").path, File(root, "cache").path, LogLevel.DEBUG),
                sink,
                TempFileSecretStore(File(root, "keys"))
            )
        try {
            val status = sink.awaitLink(seconds = 60) { it == FfiLinkStatus.Connecting }
            assertEquals(FfiLinkStatus.Connecting, status)
        } finally {
            assertTrue("shutdown within 10 s", core.shutdown(10_000u))
        }
    }
}
