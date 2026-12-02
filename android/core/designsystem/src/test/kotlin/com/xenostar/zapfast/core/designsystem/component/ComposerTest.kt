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
                ComposerPill(text, { text = it }, {}, {}, {}) {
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
        assertEquals(listOf(HapticFeedbackType.Confirm), haptics.played)
        text = ""
        rule.waitForIdle()
        assertEquals(
            0f,
            rule.onNodeWithContentDescription("Record voice message").fetchSemanticsNode().config[ZapMorphProgressKey],
            0.001f
        )
    }
}
