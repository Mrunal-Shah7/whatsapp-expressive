package com.xenostar.zapfast.service

import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.Process
import android.util.Log
import androidx.core.app.ServiceCompat
import com.xenostar.zapfast.core.bridge.ApplicationScope
import com.xenostar.zapfast.core.bridge.CoreBridge
import com.xenostar.zapfast.core.data.LinkedStore
import com.xenostar.zapfast.core.data.connectionStatus
import com.xenostar.zapfast.core.data.network.NetworkMonitor
import com.xenostar.zapfast.core.data.upload.UploadRepository
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * The connection foreground service (TRD §6.3, §7.2, spec 006). It owns the core: linked, it runs always; not linked,
 * only while ZapFast is on screen. The logic is in [ConnectionController].
 */
@AndroidEntryPoint
class ConnectionService : Service() {
    @Inject lateinit var bridge: CoreBridge

    @Inject lateinit var linkedStore: LinkedStore

    @Inject lateinit var monitor: NetworkMonitor

    @Inject lateinit var visibility: AppVisibility

    @Inject lateinit var notifications: ConnectionNotifications

    /**
     * Made with the service, which every start of ZapFast brings up: it deletes what an earlier run was still sending
     * (change 028). Not with the application, which the debug sample's own process has too.
     */
    @Inject lateinit var uploads: UploadRepository

    @Inject @ApplicationScope
    lateinit var appScope: CoroutineScope

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var controllerJob: Job? = null
    private var lastStartId = 0
    private var missedStop = false

    /** True once the controller has stopped the core itself; then `onDestroy` has nothing left to stop. */
    private var coreStopped = false

    override fun onCreate() {
        super.onCreate()
        notifications.createChannels()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        lastStartId = startId
        Log.i(TAG, "service: started (${ConnectionServiceStarter.reason(intent?.action)})")
        if (!startInForeground()) {
            stopSelf(startId)
            return START_NOT_STICKY
        }
        if (controllerJob?.isActive != true) {
            controllerJob = serviceScope.launch { runUntilDone() }
        }
        return START_STICKY
    }

    private fun startInForeground(): Boolean {
        val title = connectionStatus(bridge.state.value, monitor.currentSnapshot().usable)
        val notification = notifications.foreground(title)
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                ServiceCompat.startForeground(
                    this,
                    ConnectionNotifications.ID_CONNECTION,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_REMOTE_MESSAGING
                )
            } else {
                // The remoteMessaging type exists from API 34; below it the service starts untyped (TRD §7.2).
                startForeground(ConnectionNotifications.ID_CONNECTION, notification)
            }
            true
        } catch (refused: IllegalStateException) {
            // ForegroundServiceStartNotAllowedException is an IllegalStateException (API 31+).
            Log.w(TAG, "service: foreground start refused (${refused.javaClass.simpleName})")
            false
        } catch (refused: SecurityException) {
            Log.w(TAG, "service: foreground start refused (${refused.javaClass.simpleName})")
            false
        }
    }

    private suspend fun runUntilDone() {
        while (true) {
            val controller =
                ConnectionController(bridge, linkedStore, monitor.network, visibility.visible, notifications) {
                    Log.i(TAG, it)
                }
            coreStopped = false
            val finished = controller.run()
            coreStopped = true
            if (!finished) {
                missedStop = true
                ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
                stopSelf()
                return
            }
            if (stopSelfResult(lastStartId)) {
                ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
                return
            }
            // A newer start arrived while the controller was ending: keep going.
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        Log.i(TAG, "service: stopped")
        when {
            // The core did not stop in time: end the process so the next open starts a fresh one.
            missedStop -> Process.killProcess(Process.myPid())

            // Destroyed while the controller still ran (Android stopped the service, or the controller was cancelled
            // during its own stop): stop the core here, with the same rule for a missed deadline.
            !coreStopped -> appScope.launch {
                if (!bridge.stop()) {
                    Log.w(TAG, "service: the core did not stop in time")
                    Process.killProcess(Process.myPid())
                }
            }

            else -> Unit
        }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private companion object {
        const val TAG = "zapfast"
    }
}
