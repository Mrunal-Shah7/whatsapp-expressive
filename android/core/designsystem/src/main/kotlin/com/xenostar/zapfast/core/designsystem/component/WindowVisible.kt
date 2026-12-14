package com.xenostar.zapfast.core.designsystem.component

import android.app.KeyguardManager
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState

/**
 * Reports whether the screen is resumed, its window focused and the device unlocked (spec 016, "Read receipts"); false
 * when it leaves. The conversation and the media viewer (change 019) use the same rule.
 */
@Composable
fun WindowVisibleEffect(onChange: (Boolean) -> Unit) {
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val focused = LocalWindowInfo.current.isWindowFocused
    val context = LocalContext.current
    val latest by rememberUpdatedState(onChange)
    val resumed = lifecycle.isAtLeast(Lifecycle.State.RESUMED)
    LaunchedEffect(resumed, focused) {
        val keyguard = context.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        latest(resumed && focused && !keyguard.isKeyguardLocked)
    }
    DisposableEffect(Unit) { onDispose { latest(false) } }
}
