package com.xenostar.zapfast.feature.onboarding.permissions

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.xenostar.zapfast.feature.onboarding.LinkKey
import com.xenostar.zapfast.feature.onboarding.Navigate

/**
 * Permissions with Android's dialogs and settings (spec 007). Both permissions are read again whenever the screen
 * resumes, so a return from Android's settings updates the cards.
 */
@Composable
fun PermissionsRoute(navigate: (Navigate) -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    var reads by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { reads++ }
    var deniedForGood by rememberSaveable { mutableStateOf(false) }
    var declined by rememberSaveable { mutableStateOf(false) }

    val sdk = Build.VERSION.SDK_INT
    val granted = remember(reads) { notificationsGranted(context) }
    val enabled = remember(reads) { NotificationManagerCompat.from(context).areNotificationsEnabled() }
    val exempt = remember(reads) { batteryExempt(context) }

    val askNotifications =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
            reads++
            if (!ok && activity != null) deniedForGood = !rationaleShown(activity)
        }
    val askBattery =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            reads++
            if (!batteryExempt(context)) declined = true
        }

    val notifications = notificationsCard(sdk, granted, enabled, deniedForGood)
    PermissionsScreen(
        notifications = notifications,
        battery = batteryCard(exempt, declined),
        onBack = onBack,
        onAllowNotifications = {
            if (sdk >= NOTIFICATION_PERMISSION_SDK && notifications == CardState.Ask) {
                askNotifications.launch(NOTIFICATIONS_PERMISSION)
            } else {
                context.startActivity(notificationSettings(context))
            }
        },
        onAllowBattery = { askBattery.launch(batteryRequest(context)) },
        onNotNow = { declined = true },
        onContinue = { navigate(Navigate(LinkKey, replace = false)) }
    )
}

private fun notificationsGranted(context: Context): Boolean = Build.VERSION.SDK_INT < NOTIFICATION_PERMISSION_SDK ||
    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
    PackageManager.PERMISSION_GRANTED

@SuppressLint("InlinedApi")
private fun rationaleShown(activity: Activity): Boolean =
    activity.shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)

private fun batteryExempt(context: Context): Boolean =
    context.getSystemService(PowerManager::class.java)?.isIgnoringBatteryOptimizations(context.packageName) == true

private fun notificationSettings(context: Context): Intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
    .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)

/** Android's "Let app always run in background?" dialog; ZapFast declares REQUEST_IGNORE_BATTERY_OPTIMIZATIONS. */
@SuppressLint("BatteryLife")
private fun batteryRequest(context: Context): Intent =
    Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, "package:${context.packageName}".toUri())

// Asked only from API 33 (the check above); the constant is inlined, so it is safe to name on older versions.
@SuppressLint("InlinedApi")
private const val NOTIFICATIONS_PERMISSION = Manifest.permission.POST_NOTIFICATIONS
