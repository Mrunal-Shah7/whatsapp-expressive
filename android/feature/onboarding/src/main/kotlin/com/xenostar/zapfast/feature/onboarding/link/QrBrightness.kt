package com.xenostar.zapfast.feature.onboarding.link

import android.view.Window
import android.view.WindowManager
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect

/**
 * Holds the screen at full brightness while [active] (spec 007, F-ONB-5) and gives the previous value back after. It
 * never keeps the screen on: Android's timeout, and with it the service's 60-second stop, still apply.
 */
@Composable
fun QrBrightness(active: Boolean) {
    val window = LocalActivity.current?.window ?: return
    DisposableEffect(window, active) {
        if (!active) return@DisposableEffect onDispose {}
        val previous = window.attributes.screenBrightness
        window.setBrightness(WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_FULL)
        onDispose { window.setBrightness(previous) }
    }
}

private fun Window.setBrightness(value: Float) {
    attributes = attributes.apply { screenBrightness = value }
}
