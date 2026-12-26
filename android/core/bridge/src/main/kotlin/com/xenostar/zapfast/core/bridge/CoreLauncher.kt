package com.xenostar.zapfast.core.bridge

import android.content.Context
import android.content.pm.ApplicationInfo
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import uniffi.zapfast_ffi.CoreConfig
import uniffi.zapfast_ffi.EventSink
import uniffi.zapfast_ffi.FfiCommand
import uniffi.zapfast_ffi.LogLevel
import uniffi.zapfast_ffi.ZapCore

/** A running core, as `RealCoreBridge` drives it (change 006). */
interface CoreHandle {
    fun send(command: FfiCommand)

    /** Cancels an upload at once, not behind the commands sent before it. */
    fun cancelUpload(caller: String)

    /** Sends one of the app's own recordings; throws `FfiException` when it cannot be read (change 029). */
    fun sendVoiceFile(caller: String, chat: String, path: String, quoteId: String?)

    /** Blocks until the core has stopped or [deadlineMs] has passed; false when it missed the deadline. */
    fun shutdown(deadlineMs: UInt): Boolean
}

/** Starts a core that reports to [EventSink]; throws what `ZapCore.start` throws. */
fun interface CoreLauncher {
    fun launch(sink: EventSink): CoreHandle
}

/** Starts the real core with the app's folders and the Keystore-backed key store (TRD §6.3, §12.2). */
class AndroidCoreLauncher
@Inject
constructor(@param:ApplicationContext private val context: Context) : CoreLauncher {
    override fun launch(sink: EventSink): CoreHandle {
        val debuggable = context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0
        val config =
            CoreConfig(
                filesDir = File(context.filesDir, "zapfast").path,
                cacheDir = File(context.cacheDir, "zapfast").path,
                logLevel = if (debuggable) LogLevel.DEBUG else LogLevel.INFO
            )
        val secrets = KeystoreSecretStore(File(context.noBackupFilesDir, "keys"), KEY_ALIAS)
        return ZapCoreHandle(ZapCore.start(config, sink, secrets))
    }

    private class ZapCoreHandle(private val core: ZapCore) : CoreHandle {
        override fun send(command: FfiCommand) = core.send(command)

        override fun cancelUpload(caller: String) = core.cancelUpload(caller)

        override fun sendVoiceFile(caller: String, chat: String, path: String, quoteId: String?) =
            core.sendVoiceFile(caller, chat, path, quoteId)

        override fun shutdown(deadlineMs: UInt): Boolean = core.shutdown(deadlineMs)
    }

    private companion object {
        const val KEY_ALIAS = "zapfast_archive_wrap"
    }
}
