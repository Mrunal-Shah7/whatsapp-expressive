package com.xenostar.zapfast.core.designsystem.component

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.input.TextFieldValue
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.designsystem.theme.SchemeSource
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme
import com.xenostar.zapfast.core.testing.RecordingHaptics
import com.xenostar.zapfast.core.testing.setAnimatorScale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val MOST_LOOKS = 20
private const val LOOK_MS = 300L

/** AC-14 and AC-20 (spec 005): the mic↔send button and the composer. */
@RunWith(AndroidJUnit4::class)
class ComposerTest {
    @get:Rule
    val rule = createComposeRule()

    private var text by mutableStateOf("")
    private val haptics = RecordingHaptics()
    private var sent = 0

    /** What the caller says of a send. */
    private var answer: Boolean? = true

    private fun show() = rule.setContent {
        ZapTheme(source = SchemeSource.Preview) {
            CompositionLocalProvider(LocalHapticFeedback provides haptics) {
                ComposerPill(TextFieldValue(text), { text = it.text }, {}, {}, {}) {
                    MorphingActionButton(hasText = text.isNotEmpty(), onSend = {
                        sent++
                        true
                    })
                }
            }
        }
    }

    private fun fieldHeight() = rule.onNodeWithTag(COMPOSER_FIELD_TAG).fetchSemanticsNode().boundsInRoot.height

    @Test
    fun textHidesTheCameraAndTheFieldStopsAtSixLines() {
        show()
        rule.onNodeWithContentDescription("Attach").fetchSemanticsNode()
        rule.onNodeWithContentDescription("Camera").fetchSemanticsNode()
        val oneLine = fieldHeight()
        text = "Hi"
        rule.waitForIdle()
        rule.onAllNodesWithContentDescription("Attach").assertCountEquals(1)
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
        // The text came from outside, so only the send plays (spec 023, "One gesture, one haptic").
        assertEquals(listOf(HapticFeedbackType.Confirm), haptics.played)
        text = ""
        rule.waitForIdle()
        assertEquals(
            0f,
            rule.onNodeWithContentDescription("Record voice message").fetchSemanticsNode().config[ZapMorphProgressKey],
            0.001f
        )
    }

    /**
     * AC-7 (spec 023): the owner's own typing and deleting tick as the button turns; a text set by the app does not.
     */
    @Test
    fun onlyTypingTicks() {
        text = "Draft"
        show()
        rule.waitForIdle()
        text = ""
        rule.waitForIdle()
        assertEquals(emptyList<HapticFeedbackType>(), haptics.played)
        val field = rule.onNodeWithTag(COMPOSER_FIELD_TAG)
        field.performTextInput("H")
        field.performTextInput("i")
        assertEquals(listOf(HapticFeedbackType.SegmentTick), haptics.played)
        field.performTextClearance()
        assertEquals(List(2) { HapticFeedbackType.SegmentTick }, haptics.played)
    }

    /** AC-7 (spec 023): while editing the button does not turn, so clearing the field is silent. */
    @Test
    fun editingIsSilent() {
        text = "Old"
        rule.setContent {
            ZapTheme(source = SchemeSource.Preview) {
                CompositionLocalProvider(LocalHapticFeedback provides haptics) {
                    ComposerPill(TextFieldValue(text), { text = it.text }, {}, {}, {}, ticks = false) {
                        MorphingActionButton(hasText = text.isNotEmpty(), onSend = { true }, editing = true)
                    }
                }
            }
        }
        rule.onNodeWithTag(COMPOSER_FIELD_TAG).performTextClearance()
        assertEquals(emptyList<HapticFeedbackType>(), haptics.played)
    }

    /** AC-7 (spec 023): saving an edit plays only Confirm, though the app then empties the field and shows the mic. */
    @Test
    fun aSavedEditOnlyConfirms() {
        text = "Fixed"
        var editing by mutableStateOf(true)
        rule.setContent {
            ZapTheme(source = SchemeSource.Preview) {
                CompositionLocalProvider(LocalHapticFeedback provides haptics) {
                    ComposerPill(TextFieldValue(text), { text = it.text }, {}, {}, {}, ticks = !editing) {
                        MorphingActionButton(
                            hasText = text.isNotEmpty(),
                            onSend = {
                                text = ""
                                editing = false
                                true
                            },
                            editing = editing
                        )
                    }
                }
            }
        }
        rule.onNodeWithContentDescription("Save edit").performClick()
        rule.onNodeWithContentDescription("Record voice message").assertExists()
        assertEquals(listOf(HapticFeedbackType.Confirm), haptics.played)
    }

    /** AC-5 (spec 023): a restored composer is silent. */
    @Test
    fun aRestoredComposerIsSilent() {
        val restorer = StateRestorationTester(rule)
        restorer.setContent {
            var saved by rememberSaveable { mutableStateOf("Hi") }
            ZapTheme(source = SchemeSource.Preview) {
                CompositionLocalProvider(LocalHapticFeedback provides haptics) {
                    ComposerPill(TextFieldValue(saved), { saved = it.text }, {}, {}, {}) {
                        MorphingActionButton(hasText = saved.isNotEmpty(), onSend = { true })
                    }
                }
            }
        }
        restorer.emulateSavedInstanceStateRestore()
        assertEquals(emptyList<HapticFeedbackType>(), haptics.played)
    }

    /** Change 018: editing shows the save check, taken only with text. */
    @Test
    fun editingSavesOnlyWithText() {
        var saved = 0
        var editText by mutableStateOf("")
        rule.setContent {
            ZapTheme(source = SchemeSource.Preview) {
                MorphingActionButton(hasText = editText.isNotEmpty(), onSend = {
                    saved++
                    true
                }, editing = true)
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
                MorphingActionButton(hasText = false, onSend = { true }, micAvailable = false)
            }
        }
        val mic = rule.onNodeWithContentDescription("Record voice message").fetchSemanticsNode().config
        assertEquals("unavailable", mic[SemanticsProperties.StateDescription])
        assertTrue(SemanticsProperties.Disabled in mic)
    }

    /** Change 029: the field and its keyboard outlive the strip that lies over them while the mic is held. */
    @Test
    fun theFieldStaysUnderACover() {
        var covered by mutableStateOf(false)
        rule.setContent {
            ZapTheme(source = SchemeSource.Preview) {
                ComposerPill(
                    TextFieldValue(""),
                    {},
                    null,
                    {},
                    null,
                    cover = if (covered) ({ HoldStrip("0:04", { 0f }) }) else null
                ) { MorphingActionButton(hasText = false, onSend = { true }) }
            }
        }
        rule.onNodeWithTag(COMPOSER_FIELD_TAG).performClick().assertIsFocused()
        covered = true
        rule.waitForIdle()
        rule.onNodeWithText("0:04").assertIsDisplayed()
        rule.onNodeWithContentDescription("Attach").assertDoesNotExist()
        covered = false
        rule.waitForIdle()
        rule.onNodeWithTag(COMPOSER_FIELD_TAG).assertIsFocused()
    }

    /** Change 018: with text but not enabled, send takes no click. */
    @Test
    fun aDisabledSendTakesNoClick() {
        rule.setContent {
            ZapTheme(source = SchemeSource.Preview) {
                MorphingActionButton(hasText = true, onSend = {
                    sent++
                    true
                }, enabled = false)
            }
        }
        rule.onNodeWithContentDescription("Send").performClick()
        assertEquals(0, sent)
    }

    /** How many pixels wide the button is drawn at half its height; its corner shows what is behind it. */
    private fun drawn(label: String): Int =
        rule.onNodeWithContentDescription(label).captureToImage().toPixelMap().let { pixels ->
            (0 until pixels.width).count { pixels[it, pixels.height / 2] != pixels[0, 0] }
        }

    private fun showButton(hasText: Boolean, editing: Boolean = false, enabled: Boolean = true) = rule.setContent {
        ZapTheme(source = SchemeSource.Preview) {
            MorphingActionButton(hasText, { answer.also { sent++ } }, enabled = enabled, editing = editing)
        }
    }

    /** [drawn] once it no longer changes: on a slow machine a picture can be a few frames behind the clock. */
    private fun settled(label: String): Int {
        var last = -1
        repeat(MOST_LOOKS) {
            rule.mainClock.advanceTimeBy(LOOK_MS)
            rule.waitForIdle()
            val now = drawn(label)
            if (now == last) return now
            last = now
        }
        return last
    }

    private fun shrinks(label: String): Boolean {
        val rest = settled(label)
        rule.onNodeWithContentDescription(label).performTouchInput { down(center) }
        val held = settled(label)
        rule.onNodeWithContentDescription(label).performTouchInput { cancel() }
        // The spring may leave one edge pixel a shade off.
        assertEquals("$label at rest again", rest.toFloat(), settled(label).toFloat(), 1f)
        if (held < rest) assertEquals("$label shrinks to 92 %", 0.92f, held.toFloat() / rest, 0.02f)
        return held < rest
    }

    /** AC-4 (spec 025): send and save shrink while held; the mic and a switched-off button do not. */
    @Test
    fun sendShrinksWhileHeld() {
        showButton(hasText = true)
        assertTrue(shrinks("Send"))
    }

    @Test
    fun saveShrinksWhileHeld() {
        showButton(hasText = true, editing = true)
        assertTrue(shrinks("Save edit"))
    }

    @Test
    fun aSwitchedOffSendStaysAtRest() {
        showButton(hasText = true, enabled = false)
        assertFalse(shrinks("Send"))
    }

    @Test
    fun theMicStaysAtRest() {
        showButton(hasText = false)
        assertFalse(shrinks("Record voice message"))
    }

    @Test
    fun reducedMotionDoesNotShrink() {
        setAnimatorScale(0f)
        try {
            showButton(hasText = true)
            assertFalse(shrinks("Send"))
        } finally {
            setAnimatorScale(1f)
        }
    }

    /** A finger on the very edge is still on the button once it has shrunk. */
    @Test
    fun aTapOnTheEdgeSends() {
        showButton(hasText = true)
        rule.onNodeWithContentDescription("Send").performTouchInput {
            down(Offset(1f, centerY))
            advanceEventTime(200)
            move()
            up()
        }
        rule.waitForIdle()
        assertEquals(1, sent)
    }

    /** AC-7 (spec 025): one haptic per tap, by what became of it. */
    @Test
    fun aTapPlaysWhatBecameOfIt() {
        rule.setContent {
            ZapTheme(source = SchemeSource.Preview) {
                CompositionLocalProvider(LocalHapticFeedback provides haptics) {
                    MorphingActionButton(hasText = true, onSend = { answer })
                }
            }
        }
        for (told in listOf(true, false, null)) {
            answer = told
            rule.onNodeWithContentDescription("Send").performClick()
        }
        assertEquals(listOf(HapticFeedbackType.Confirm, HapticFeedbackType.Reject), haptics.played)
    }
}
