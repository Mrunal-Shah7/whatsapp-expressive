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

/**
 * An existing archive whose key can no longer be read: the core shows `Failed`, writes nothing to the store, and
 * leaves the archive as it was (spec 004, "Lost Keystore key", AC-5).
 */
@RunWith(AndroidJUnit4::class)
class LostKeyTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var root: File

    @Before
    fun offlineAndFolders() {
        assertOffline(context)
        root = File(context.cacheDir, "lostkey-${System.nanoTime()}").apply { mkdirs() }
    }

    @After
    fun cleanUp() {
        // Not there when the device was online: that failure must be the one that is told.
        if (::root.isInitialized) root.deleteRecursively()
    }

    private fun config() = CoreConfig(File(root, "files").path, File(root, "cache").path, LogLevel.DEBUG)

    @Test
    fun anUnreadableKeyNeverReplacesTheArchiveKey() {
        // First start: the core makes the archive and its key.
        val first = CollectingSink()
        val core = ZapCore.start(config(), first, TempFileSecretStore(File(root, "keys")))
        try {
            first.awaitLink(seconds = 60) { it == FfiLinkStatus.Connecting }
        } finally {
            assertTrue(core.shutdown(10_000u))
        }
        val archive = File(root, "files/state/accounts/1/archive.db")
        assertTrue("the first start made the archive", archive.isFile)
        val size = archive.length()
        val modified = archive.lastModified()

        // Second start: the key cannot be read.
        val store = RecordingSecretStore()
        val second = CollectingSink()
        val again = ZapCore.start(config(), second, store)
        try {
            val status = second.awaitLink(seconds = 30) { it is FfiLinkStatus.Failed }
            assertTrue(status is FfiLinkStatus.Failed)
            assertEquals(
                "nothing written to the store",
                emptyList<String>(),
                synchronized(store.writes) {
                    store.writes.toList()
                }
            )
            assertEquals(size, archive.length())
            assertEquals(modified, archive.lastModified())
        } finally {
            assertTrue(again.shutdown(10_000u))
        }
    }
}
