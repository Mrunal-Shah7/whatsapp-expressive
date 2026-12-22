package com.xenostar.zapfast.core.designsystem.theme

import android.app.UiModeManager
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

/**
 * The phone's contrast setting, 0 (standard) to 1 (high), followed while it changes. Android has it from 14 on; before
 * that, and when it is lowered, it is standard.
 */
@Composable
internal fun rememberPhoneContrast(): Double =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) followContrast() else 0.0

@RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
@Composable
private fun followContrast(): Double {
    val context = LocalContext.current
    val manager = remember(context) { context.getSystemService(UiModeManager::class.java) } ?: return 0.0
    var contrast by remember(manager) { mutableFloatStateOf(manager.contrast) }
    DisposableEffect(manager) {
        val listener = UiModeManager.ContrastChangeListener { contrast = it }
        manager.addContrastChangeListener(context.mainExecutor, listener)
        // It may have changed between the first read and the listener.
        contrast = manager.contrast
        onDispose { manager.removeContrastChangeListener(listener) }
    }
    return contrast.coerceAtLeast(0f).toDouble()
}
