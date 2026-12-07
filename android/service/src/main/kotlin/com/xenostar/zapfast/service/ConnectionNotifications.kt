package com.xenostar.zapfast.service

import android.Manifest
import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.xenostar.zapfast.core.data.ConnectionStatus
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The connection notification (channel `connection`) and the failure notification (channel `errors`), spec 006.
 * Without the notification permission nothing is posted; the service still runs.
 */
@Singleton
class ConnectionNotifications
@Inject
constructor(@param:ApplicationContext private val context: Context) :
    ConnectionNotifier {
    private val manager = NotificationManagerCompat.from(context)

    fun createChannels() {
        manager.createNotificationChannelsCompat(
            listOf(
                NotificationChannelCompat.Builder(CHANNEL_CONNECTION, NotificationManagerCompat.IMPORTANCE_MIN)
                    .setName(context.getString(R.string.channel_connection))
                    .setShowBadge(false)
                    .setSound(null, null)
                    .setVibrationEnabled(false)
                    .build(),
                NotificationChannelCompat.Builder(CHANNEL_ERRORS, NotificationManagerCompat.IMPORTANCE_DEFAULT)
                    .setName(context.getString(R.string.channel_errors))
                    .build()
            )
        )
    }

    /** The connection notification for [title]: silent, ongoing, the title only. */
    fun foreground(title: ConnectionStatus): Notification = NotificationCompat.Builder(context, CHANNEL_CONNECTION)
        .setSmallIcon(R.drawable.ic_stat_bolt)
        .setContentTitle(context.getString(title.text))
        .setOngoing(true)
        .setSilent(true)
        .setShowWhen(false)
        .setCategory(NotificationCompat.CATEGORY_SERVICE)
        .setPriority(NotificationCompat.PRIORITY_MIN)
        .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
        .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
        .setContentIntent(open(REQUEST_CONNECTION))
        .build()

    override fun showTitle(title: ConnectionStatus) {
        post(ID_CONNECTION, foreground(title))
    }

    override fun showFailure() {
        val notification = NotificationCompat.Builder(context, CHANNEL_ERRORS)
            .setSmallIcon(R.drawable.ic_stat_bolt)
            .setContentTitle(context.getString(R.string.failure_title))
            .setContentText(context.getString(R.string.failure_text))
            .setOnlyAlertOnce(true)
            .setAutoCancel(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(open(REQUEST_FAILURE))
            .build()
        post(ID_FAILURE, notification)
    }

    override fun clearFailure() {
        manager.cancel(ID_FAILURE)
    }

    private fun post(id: Int, notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            // A runtime permission from API 33; onboarding asks for it (item 6).
            val granted =
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                    PackageManager.PERMISSION_GRANTED
            if (granted) manager.notify(id, notification)
        } else if (manager.areNotificationsEnabled()) {
            // API 31 and 32 have no such permission: notifications are on unless the owner turned them off.
            @Suppress("MissingPermission")
            manager.notify(id, notification)
        }
    }

    /** Opens ZapFast's screen; none when the package has no launcher activity (a test APK). */
    private fun open(requestCode: Int): PendingIntent? {
        val launch = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: return null
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        return PendingIntent.getActivity(
            context,
            requestCode,
            launch,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
    }

    companion object {
        const val CHANNEL_CONNECTION = "connection"
        const val CHANNEL_ERRORS = "errors"
        const val ID_CONNECTION = 1
        const val ID_FAILURE = 2
        private const val REQUEST_CONNECTION = 0
        private const val REQUEST_FAILURE = 1
    }
}
