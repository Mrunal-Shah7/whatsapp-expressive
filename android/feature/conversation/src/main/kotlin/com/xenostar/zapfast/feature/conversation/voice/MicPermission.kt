package com.xenostar.zapfast.feature.conversation.voice

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.net.toUri

/** The microphone's permission, as the phone has it. */
@Stable
internal class MicPermission(val granted: () -> Boolean, val ask: () -> Unit)

/** [onRefused] says whether it was refused for good: the phone then asks no more. */
@Composable
internal fun rememberMicPermission(onRefused: (Boolean) -> Unit): MicPermission {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val latestRefused by rememberUpdatedState(onRefused)
    var refusals by rememberSaveable { mutableIntStateOf(0) }
    var reasonBefore by rememberSaveable { mutableStateOf(false) }

    // Whether Android would have a reason shown: it stops when the owner refused for good.
    fun reason() = activity?.shouldShowRequestPermissionRationale(Manifest.permission.RECORD_AUDIO) == true
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (!ok) {
            refusals++
            latestRefused(!reason() && refusedForGood(reasonBefore, refusals))
        }
    }
    return remember(context, launcher) {
        MicPermission({ hasMicrophone(context) }) {
            reasonBefore = reason()
            launcher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }
}

/** With no reason to be shown afterwards: closing the first question without an answer looks the same, and is not. */
internal fun refusedForGood(reasonBefore: Boolean, refusals: Int): Boolean = reasonBefore || refusals > 1

private fun hasMicrophone(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

/** ZapFast's page in the phone's settings. */
internal fun appSettings(context: Context): Intent =
    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:${context.packageName}".toUri())
