package com.xenostar.zapfast.core.designsystem.component

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.input.TextFieldValue
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.designsystem.haptics.RecordingHaptics
import com.xenostar.zapfast.core.designsystem.theme.SchemeSource
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** AC-14 and AC-20 (spec 005): the mic↔send button and the composer. */
@RunWith(AndroidJUnit4::class)
class ComposerTest {
    @get:Rule
    val rule = createComposeRule()

    private var text by mutableStateOf("")
    private val haptics = RecordingHaptics()
    private var sent = 0

    private fun show() = rule.setContent {
        ZapTheme(source = SchemeSource.Preview) {
            CompositionLocalProvider(LocalHapticFeedback provides haptics) {
                ComposerPill(TextFieldValue(text), { text = it.text }, {}, {}, {}) {
                    MorphingActionButton(hasText = text.isNotEmpty(), onSend = { sent++ })
                }
            }
        }
    }

    private fun fieldHeight() = rule.onNodeWithTag(COMPOSER_FIELD_TAG).fetchSemanticsNode().boundsInRoot.height

    @Test
    fun textHidesAttachAndCameraAndTheFieldStopsAtSixLines() {
        show()
        rule.onNodeWithContentDescription("Attach").fetchSemanticsNode()
        rule.onNodeWithContentDescription("Camera").fetchSemanticsNode()
        val oneLine = fieldHeight()
        text = "Hi"
        rule.waitForIdle()
        rule.onAllNodesWithContentDescription("Attach").assertCountEquals(0)
        rule.onAllNodesWithContentDescription("Camera").assertCountEquals(0)
        text = (1..6).joinToString("\n") { "Line $it" }
        rule.waitForIdle()
        val sixLines = fieldHeight()
        text = (1..10).joinToString("\n") { "Line $it" }
        rule.waitForIdle()
        assertTrue("six lines $sixLines vs one $oneLine", sixLines > oneLine * 4)
        assertEquals(sixLines, fieldHeight(), 0.5f)
    }

    @Test
    fun theButtonMorphsBetweenMicAndSendAndSendConfirms() {
        show()
        val mic = rule.onNodeWithContentDescription("Record voice message")
        assertEquals(0f, mic.fetchSemanticsNode().config[ZapMorphProgressKey], 0.001f)
        text = "Hi"
        rule.waitForIdle()
        val send = rule.onNodeWithContentDescription("Send")
        assertEquals(1f, send.fetchSemanticsNode().config[ZapMorphProgressKey], 0.001f)
        assertTrue(SemanticsProperties.Role in send.fetchSemanticsNode().config)
        send.performClick()
        rule.waitForIdle()
        assertEquals(1, sent)
        assertEquals(listOf(HapticFeedbackType.SegmentTick, HapticFeedbackType.Confirm), haptics.played)
        text = ""
        rule.waitForIdle()
        assertEquals(
            0f,
            rule.onNodeWithContentDescription("Record voice message").fetchSemanticsNode().config[ZapMorphProgressKey],
            0.001f
        )
    }

    /** AC-2 (change 018): the morph ticks each way, and not when first drawn. */
    @Test
    fun morphTicksBothWays() {
        text = "Hi"
        show()
        rule.waitForIdle()
        assertEquals(emptyList<HapticFeedbackType>(), haptics.played)
        text = ""
        rule.waitForIdle()
        text = "Again"
        rule.waitForIdle()
        assertEquals(listOf(HapticFeedbackType.SegmentTick, HapticFeedbackType.SegmentTick), haptics.played)
    }

    /** Change 018: editing shows the save check, taken only with text. */
    @Test
    fun editingSavesOnlyWithText() {
        var saved = 0
        var editText by mutableStateOf("")
        rule.setContent {
            ZapTheme(source = SchemeSource.Preview) {
                MorphingActionButton(hasText = editText.isNotEmpty(), onSend = { saved++ }, editing = true)
            }
        }
        val save = rule.onNodeWithContentDescription("Save edit")
        assertEquals(1f, save.fetchSemanticsNode().config[ZapMorphProgressKey], 0.001f)
        assertTrue(SemanticsProperties.Disabled in save.fetchSemanticsNode().config)
        save.performClick()
        assertEquals(0, saved)
        editText = "Fixed"
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Save edit").performClick()
        assertEquals(1, saved)
    }

    /** Change 018: an unavailable mic takes nothing and says so. */
    @Test
    fun anUnavailableMicReadsAsUnavailable() {
        rule.setContent {
            ZapTheme(source = SchemeSource.Preview) {
                MorphingActionButton(hasText = false, onSend = {}, micAvailable = false)
            }
        }
        val mic = rule.onNodeWithContentDescription("Record voice message").fetchSemanticsNode().config
        assertEquals("unavailable", mic[SemanticsProperties.StateDescription])
        assertTrue(SemanticsProperties.Disabled in mic)
    }

    /** Change 018: with text but not enabled, send takes no click. */
    @Test
    fun aDisabledSendTakesNoClick() {
        rule.setContent {
            ZapTheme(source = SchemeSource.Preview) {
                MorphingActionButton(hasText = true, onSend = { sent++ }, enabled = false)
            }
        }
        rule.onNodeWithContentDescription("Send").performClick()
        assertEquals(0, sent)
    }
}
