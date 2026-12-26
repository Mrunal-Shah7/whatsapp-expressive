package com.xenostar.zapfast.core.designsystem.component

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.designsystem.theme.SchemeSource
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme
import com.xenostar.zapfast.core.testing.RecordingHaptics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** AC-15 (spec 005): always 28 bars; dragging seeks with a Segment tick per bar crossed. */
@RunWith(AndroidJUnit4::class)
class WaveformTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun anyNumberOfSamplesMakes28Bars() {
        assertEquals(List(28) { 0f }, resampleTo28(emptyList()))
        val seven = listOf(0.1f, 0.2f, 0.3f, 0.4f, 0.5f, 0.6f, 0.7f)
        assertEquals(28, resampleTo28(seven).size)
        assertEquals(0.1f, resampleTo28(seven).first())
        assertEquals(0.7f, resampleTo28(seven).last())
        val exact = List(28) { it / 27f }
        assertEquals(exact, resampleTo28(exact))
        val many = List(500) { if (it == 499) 2f else 0.25f }
        assertEquals(28, resampleTo28(many).size)
        assertEquals(1f, resampleTo28(many).last()) // clamped
        assertEquals(0.25f, resampleTo28(many).first())
    }

    @Test
    fun draggingAcrossSeeksAndTicksPerBar() {
        val haptics = RecordingHaptics()
        val seeks = mutableListOf<Float>()
        rule.setContent {
            ZapTheme(source = SchemeSource.Preview) {
                CompositionLocalProvider(LocalHapticFeedback provides haptics) {
                    WaveformSeekBar(List(40) { 0.5f }, { 0f }, { seeks += it }, "0:00", Modifier.testTag("wave"))
                }
            }
        }
        rule.onNodeWithTag("wave").performTouchInput {
            down(Offset(1f, centerY))
            moveTo(Offset(viewConfiguration.touchSlop + 2f, centerY))
            repeat(STEPS) { moveTo(Offset(width * (it + 1) / STEPS - 1f, centerY)) }
        }
        rule.waitForIdle()
        assertEquals("only the bars follow the finger", emptyList<Float>(), seeks)
        rule.onNodeWithTag("wave").performTouchInput { up() }
        rule.waitForIdle()
        assertEquals("one seek, where it lifts", 1, seeks.size)
        assertTrue("last ${seeks.last()}", seeks.last() > 0.99f)
        // One tick for each bar between the touch slop and the end.
        assertTrue("ticks ${haptics.played.size}", haptics.played.size >= WAVEFORM_BARS - 2)
        assertTrue(haptics.played.all { it == HapticFeedbackType.SegmentTick })
    }

    private companion object {
        const val STEPS = 20
    }
}
