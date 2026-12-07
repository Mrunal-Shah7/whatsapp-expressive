package com.xenostar.zapfast.service

import com.xenostar.zapfast.core.data.network.AndroidNetworkMonitor
import com.xenostar.zapfast.core.data.network.NetworkSnapshot
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** In airplane mode the monitor reports no usable network at once (spec 006 AC-6). */
@RunWith(AndroidJUnit4::class)
class NetworkMonitorTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Before
    fun offline() {
        assertOffline(context)
    }

    @After
    fun cancelScope() {
        scope.cancel()
    }

    @Test
    fun airplaneModeIsNotUsable() = runBlocking {
        val monitor = AndroidNetworkMonitor(context, scope)
        val none = NetworkSnapshot(usable = false, handle = null)
        assertEquals(none, monitor.currentSnapshot())
        assertEquals(none, withTimeout(FIRST_SNAPSHOT_MS) { monitor.network.first() })
    }

    private companion object {
        const val FIRST_SNAPSHOT_MS = 5_000L
    }
}
