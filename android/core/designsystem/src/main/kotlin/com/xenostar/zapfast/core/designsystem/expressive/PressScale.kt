package com.xenostar.zapfast.core.designsystem.expressive

import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.util.lerp

/**
 * Shrinks to [pressed] while [source] is pressed, on the fast spring (DESIGN §7). Put it inside the tap area, so a
 * finger on the edge stays on it. At rest it adds no layer: a list can have it on every row.
 */
@Composable
fun Modifier.zapPressScale(source: InteractionSource, pressed: Float): Modifier {
    val progress = pressProgress(source)
    if (progress == 0f) return this
    return graphicsLayer {
        val scale = lerp(1f, pressed, progress)
        scaleX = scale
        scaleY = scale
    }
}
