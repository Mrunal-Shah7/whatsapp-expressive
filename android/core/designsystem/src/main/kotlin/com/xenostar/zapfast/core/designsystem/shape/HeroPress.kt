package com.xenostar.zapfast.core.designsystem.shape

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.pointer.pointerInput
import androidx.graphics.shapes.Morph

/**
 * A hero shape that turns into a circle under a finger (DESIGN §7). The press ends on lift and when the page takes the
 * drag. Without a [shape] it is a circle that answers no finger.
 */
internal class HeroPress(shape: HeroShape?) {
    private val morph = shape?.let { Morph(it.polygon(), CirclePolygon) }

    var pressed by mutableStateOf(false)
        private set

    val modifier: Modifier =
        if (shape == null) {
            Modifier
        } else {
            Modifier.pointerInput(this) {
                detectTapGestures(onPress = {
                    pressed = true
                    tryAwaitRelease()
                    pressed = false
                })
            }
        }

    /** The shape at [progress] of the way to the circle. */
    fun at(progress: Float): Shape = if (morph == null) CircleShape else MorphShape(morph, progress)
}

@Composable
internal fun rememberHeroPress(shape: HeroShape?): HeroPress = remember(shape) { HeroPress(shape) }
