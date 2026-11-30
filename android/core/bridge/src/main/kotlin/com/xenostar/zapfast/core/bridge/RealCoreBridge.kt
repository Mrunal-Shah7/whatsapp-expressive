package com.xenostar.zapfast.core.bridge

import android.content.Context
import android.content.pm.ApplicationInfo
import android.util.Log
import com.xenostar.zapfast.core.model.CoreState
import com.xenostar.zapfast.core.model.LinkStatus
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import uniffi.zapfast_ffi.CoreConfig
import uniffi.zapfast_ffi.EventSink
import uniffi.zapfast_ffi.FfiCommand
import uniffi.zapfast_ffi.FfiEvent
import uniffi.zapfast_ffi.FfiLinkStatus
import uniffi.zapfast_ffi.LogLevel
import uniffi.zapfast_ffi.ZapCore

/** Starts the real core with the app's folders and the Keystore-backed key store (TRD §6.3, §12.2). */
@Singleton
class RealCoreBridge
@Inject
constructor(
    @param:ApplicationContext private val context: Context,
    @param:ApplicationScope private val scope: CoroutineScope
) : CoreBridge {
    private val mutableState = MutableStateFlow<CoreState>(CoreState.Stopped)
    private val mutableErrors = MutableSharedFlow<String>()
    override val state: StateFlow<CoreState> = mutableState.asStateFlow()
    override val errors: SharedFlow<String> = mutableErrors.asSharedFlow()

    @Volatile private var core: ZapCore? = null

    override fun start() {
        if (!mutableState.compareAndSet(CoreState.Stopped, CoreState.Starting)) return
        scope.launch(Dispatchers.IO) {
            try {
                val debuggable = context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0
                val config =
                    CoreConfig(
                        filesDir = File(context.filesDir, "zapfast").path,
                        cacheDir = File(context.cacheDir, "zapfast").path,
                        logLevel = if (debuggable) LogLevel.DEBUG else LogLevel.INFO
                    )
                val secrets = KeystoreSecretStore(File(context.noBackupFilesDir, "keys"), KEY_ALIAS)
                core = ZapCore.start(config, Sink(), secrets)
            } catch (@Suppress("TooGenericExceptionCaught") error: Throwable) {
                // A library that does not load (UnsatisfiedLinkError) included: the screen shows it, no crash.
                mutableState.value = CoreState.Failed("Could not start the core: ${error.message ?: error}")
            }
        }
    }

    override fun send(command: FfiCommand) {
        val running = core
        if (running == null) {
            scope.launch { mutableErrors.emit("The core is not running") }
            return
        }
        running.send(command)
    }

    override fun shutdown(deadlineMs: UInt): Boolean {
        val running = core ?: return true
        val finished = running.shutdown(deadlineMs)
        if (finished) {
            core = null
            mutableState.value = CoreState.Stopped
        }
        return finished
    }

    /** Called on the bridge's event thread, in order; it may block (TRD §5.5). */
    private inner class Sink : EventSink {
        override fun onEvent(event: FfiEvent) {
            try {
                when (event) {
                    is FfiEvent.Link -> mutableState.value = CoreState.Running(event.status.toModel())
                    is FfiEvent.Error -> runBlocking { mutableErrors.emit(event.message) }
                }
            } catch (@Suppress("TooGenericExceptionCaught") error: Throwable) {
                Log.e(TAG, "an event could not be delivered: ${error.javaClass.simpleName}")
            }
        }
    }

    private companion object {
        const val TAG = "zapfast"
        const val KEY_ALIAS = "zapfast_archive_wrap"
    }
}

/** The core's link status as the app's own type. */
internal fun FfiLinkStatus.toModel(): LinkStatus = when (this) {
    FfiLinkStatus.Starting -> LinkStatus.Starting
    is FfiLinkStatus.Unlinked -> LinkStatus.Unlinked(pairCode)
    FfiLinkStatus.Connecting -> LinkStatus.Connecting
    FfiLinkStatus.Connected -> LinkStatus.Connected
    is FfiLinkStatus.Disconnected -> LinkStatus.Disconnected(reason)
    FfiLinkStatus.LoggedOut -> LinkStatus.LoggedOut
    is FfiLinkStatus.Failed -> LinkStatus.Failed(reason)
}
