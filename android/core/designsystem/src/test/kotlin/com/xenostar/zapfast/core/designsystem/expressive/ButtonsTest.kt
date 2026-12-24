package com.xenostar.zapfast.core.designsystem.expressive

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.designsystem.generated.ZapIcons
import com.xenostar.zapfast.core.designsystem.theme.SchemeSource
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme
import com.xenostar.zapfast.core.testing.RecordingHaptics
import com.xenostar.zapfast.core.testing.setAnimatorScale
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** AC-9 (spec 023): the buttons' corners (DESIGN §6), their press and the sound button's haptics. */
@RunWith(AndroidJUnit4::class)
class ButtonsTest {
    @get:Rule
    val rule = createComposeRule()

    private val source = MutableInteractionSource()
    private var progress = -1f

    @After
    fun restore() = setAnimatorScale(1f)

    private fun corner(shape: PressShape, height: Float): Float {
        val outline = shape.createOutline(Size(300f, height), LayoutDirection.Ltr, Density(1f))
        return (outline as Outline.Rounded).roundRect.topLeftCornerRadius.x
    }

    private fun corners(rest: Dp?, pressed: Dp, height: Float) =
        corner(PressShape(0f, rest, pressed), height) to corner(PressShape(1f, rest, pressed), height)

    @Test
    fun cornersAreTheDesigns() {
        val sizes = ZapButtonSize.entries.associateWith { corners(it.rest, it.pressed, it.height.value) }
        assertEquals(20f to 12f, sizes[ZapButtonSize.Small])
        assertEquals(28f to 16f, sizes[ZapButtonSize.Medium])
        assertEquals(32f to 16f, sizes[ZapButtonSize.Primary])
    }

    /** The conversation's jump button (spec 025). */
    @Test
    fun theSmallFabGoesFrom12To8() = assertEquals(12f to 8f, corners(SmallFabRest, SmallFabPressed, 40f))

    /** Large text makes a button taller: full stays full. */
    @Test
    fun aTallerButtonStaysAPill() = assertEquals(28f to 12f, corners(null, 12.dp, 56f))

    /** The spring overshoots: the corner never leaves the shape. */
    @Test
    fun anOvershootStaysInTheShape() {
        assertEquals(20f, corner(PressShape(-0.2f, null, 12.dp), 40f), 0.001f)
        assertTrue(corner(PressShape(5f, null, 12.dp), 40f) >= 0f)
    }

    private fun showProgress() {
        rule.setContent { ZapTheme(source = SchemeSource.Preview) { progress = pressProgress(source) } }
        rule.waitForIdle()
    }

    /** A finger that slides off cancels the press, and the shape returns. */
    @Test
    fun aPressSpringsAndSlidingOffReturns() {
        showProgress()
        assertEquals(0f, progress, 0f)
        val press = PressInteraction.Press(Offset.Zero)
        source.tryEmit(press)
        rule.waitForIdle()
        assertEquals(1f, progress, 0.001f)
        source.tryEmit(PressInteraction.Cancel(press))
        rule.waitForIdle()
        assertEquals(0f, progress, 0.001f)
    }

    @Test
    fun reducedMotionKeepsTheRestShape() {
        setAnimatorScale(0f)
        showProgress()
        source.tryEmit(PressInteraction.Press(Offset.Zero))
        rule.waitForIdle()
        assertEquals(0f, progress, 0f)
    }

    /** The player's sound button (spec 023, "Haptics"). */
    @Test
    fun theSoundButtonPlaysItsNewState() {
        val haptics = RecordingHaptics()
        var on by mutableStateOf(true)
        rule.setContent {
            ZapTheme(source = SchemeSource.Preview) {
                CompositionLocalProvider(LocalHapticFeedback provides haptics) {
                    ZapSoundButton(on, ZapIcons.VolumeUp, ZapIcons.VolumeOff, "Sound", { on = !on }, Color.White)
                }
            }
        }
        rule.waitForIdle()
        assertEquals(emptyList<HapticFeedbackType>(), haptics.played)
        rule.onNodeWithContentDescription("Sound").performClick()
        rule.onNodeWithContentDescription("Sound").performClick()
        assertEquals(listOf(HapticFeedbackType.ToggleOff, HapticFeedbackType.ToggleOn), haptics.played)
    }
}
