package com.xenostar.zapfast.service

import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.content.ContextCompat

/** Starts the connection service with the reason as its action; a refused start is logged, never thrown. */
object ConnectionServiceStarter {
    const val ACTION_SCREEN = "com.xenostar.zapfast.service.START_SCREEN"
    const val ACTION_BOOT = "com.xenostar.zapfast.service.START_BOOT"
    const val ACTION_UPDATE = "com.xenostar.zapfast.service.START_UPDATE"

    /** False when Android refused to start the service in the foreground. */
    fun start(context: Context, action: String): Boolean = try {
        ContextCompat.startForegroundService(context, Intent(context, ConnectionService::class.java).setAction(action))
        true
    } catch (refused: IllegalStateException) {
        // ForegroundServiceStartNotAllowedException is an IllegalStateException (API 31+).
        Log.w(TAG, "service: foreground start refused (${refused.javaClass.simpleName})")
        false
    } catch (refused: SecurityException) {
        Log.w(TAG, "service: foreground start refused (${refused.javaClass.simpleName})")
        false
    }

    /** The reason a start's action names: `screen`, `boot` or `update`; `restart` for a sticky restart. */
    fun reason(action: String?): String = when (action) {
        ACTION_SCREEN -> "screen"
        ACTION_BOOT -> "boot"
        ACTION_UPDATE -> "update"
        null -> "restart"
        else -> "other"
    }

    private const val TAG = "zapfast"
}
