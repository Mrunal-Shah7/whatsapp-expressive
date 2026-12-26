package com.xenostar.zapfast.core.bridge

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.xenostar.zapfast.core.model.CoreState
import com.xenostar.zapfast.core.model.LinkStatus
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import uniffi.zapfast_ffi.CoreConfig
import uniffi.zapfast_ffi.FfiCommand
import uniffi.zapfast_ffi.LogLevel
import uniffi.zapfast_ffi.ZapCore

/** The real core, offline, through `RealCoreBridge`: it stops off the main thread and starts again (spec 006 AC-11). */
@RunWith(AndroidJUnit4::class)
class StopTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private lateinit var root: File

    @Volatile private var shutdownThread: String? = null

    @Before
    fun offlineAndFolders() {
        assertOffline(context)
        root = File(context.cacheDir, "stop-${System.nanoTime()}").apply { mkdirs() }
    }

    @After
    fun cleanUp() {
        scope.cancel()
        root.deleteRecursively()
    }

    private val launcher = CoreLauncher { sink ->
        val core =
            ZapCore.start(
                CoreConfig(File(root, "files").path, File(root, "cache").path, LogLevel.DEBUG),
                sink,
                TempFileSecretStore(File(root, "keys"))
            )
        object : CoreHandle {
            override fun send(command: FfiCommand) = core.send(command)

            override fun cancelUpload(caller: String) = Unit

            override fun sendVoiceFile(caller: String, chat: String, path: String, quoteId: String?) = Unit

            override fun shutdown(deadlineMs: UInt): Boolean {
                shutdownThread = Thread.currentThread().name
                return core.shutdown(deadlineMs)
            }
        }
    }

    @Test
    fun theCoreStopsOffTheMainThreadAndStartsAgain() = runBlocking {
        val bridge = RealCoreBridge(launcher, scope)

        bridge.start()
        awaitConnecting(bridge)
        val stopped = withTimeout(STOP_MS) { withContext(Dispatchers.Main) { bridge.stop() } }
        assertTrue("stopped within the deadline", stopped)
        assertEquals(CoreState.Stopped, bridge.state.value)
        assertTrue(shutdownThread.orEmpty(), shutdownThread.orEmpty().startsWith("DefaultDispatcher-worker-"))

        bridge.start()
        awaitConnecting(bridge)
        assertTrue("stopped again", withTimeout(STOP_MS) { bridge.stop() })
    }

    private suspend fun awaitConnecting(bridge: CoreBridge) {
        withTimeout(FIRST_STATE_MS) {
            bridge.state.first { it == CoreState.Running(LinkStatus.Connecting) }
        }
    }

    private companion object {
        const val FIRST_STATE_MS = 60_000L
        const val STOP_MS = 15_000L
    }
}
