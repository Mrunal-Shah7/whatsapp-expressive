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
import androidx.lifecycle.LifecycleEventObserver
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

/**
 * Reports whether the screen is resumed and the device unlocked (change 025): what the owner can see, also while a menu
 * over it has the focus. False when it leaves. It says so within the pause itself: after one there may be no frame, and
 * what arrives meanwhile must not count as seen.
 */
@Composable
fun WindowOnScreenEffect(onChange: (Boolean) -> Unit) {
    val owner = LocalLifecycleOwner.current
    val focused = LocalWindowInfo.current.isWindowFocused
    val context = LocalContext.current
    val latest by rememberUpdatedState(onChange)
    val unlocked = {
        !(context.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager).isKeyguardLocked
    }
    DisposableEffect(owner) {
        val observer =
            LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) latest(unlocked())
                if (event == Lifecycle.Event.ON_PAUSE) latest(false)
            }
        owner.lifecycle.addObserver(observer)
        onDispose {
            owner.lifecycle.removeObserver(observer)
            latest(false)
        }
    }
    // The focus only says when to look at the lock again.
    LaunchedEffect(focused) {
        latest(owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) && unlocked())
    }
}
