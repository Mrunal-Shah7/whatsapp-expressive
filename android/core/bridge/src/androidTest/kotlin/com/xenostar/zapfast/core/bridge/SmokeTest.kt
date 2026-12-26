package com.xenostar.zapfast.core.bridge

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import org.junit.After
import org.junit.Assert.assertEquals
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
    fun offlineAndFolders() {
        assertOffline(context)
        root = File(context.cacheDir, "smoke-${System.nanoTime()}").apply { mkdirs() }
    }

    @After
    fun cleanUp() {
        // Not there when the device was online: that failure must be the one that is told.
        if (::root.isInitialized) root.deleteRecursively()
    }

    @Test
    fun theRealCoreStartsOfflineReportsConnectingAndShutsDown() {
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
