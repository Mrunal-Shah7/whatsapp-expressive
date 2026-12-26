package com.xenostar.zapfast.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.designsystem.shape.BubblePosition
import com.xenostar.zapfast.core.designsystem.theme.SchemeSource
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme
import com.xenostar.zapfast.core.testing.Variant
import com.xenostar.zapfast.core.testing.captureZap
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private val all = setOf(Variant.Dark, Variant.Light, Variant.Amoled, Variant.DarkLargeFont)
private val both = setOf(Variant.Dark, Variant.Light)
private val levels = List(64) { ((it * 37) % 17) / 16f }

/** AC-1, AC-11 and AC-12 (spec 029): the looks of a voice note, an audio file and a recording. */
@RunWith(AndroidJUnit4::class)
class VoiceNoteTest {
    @get:Rule
    val rule = createComposeRule()

    @Composable
    private fun Note(
        outgoing: Boolean,
        button: VoiceButton,
        time: String,
        progress: Float = 0f,
        unplayed: Boolean = false,
        bars: List<Float> = levels
    ) = MessageBubble(outgoing, BubblePosition.Single, metaInContent = true) {
        VoiceNoteContent(
            bars,
            { progress },
            button,
            time,
            unplayed,
            "1.5×",
            {},
            {},
            {},
            { BubbleMeta("12:46", ticks = if (outgoing) MessageTicks.Read else MessageTicks.None) }
        )
    }

    @Composable
    private fun Notes() = Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Note(false, VoiceButton.Play, "0:42", unplayed = true)
        Note(false, VoiceButton.Pause, "0:17", progress = 0.4f)
        Note(true, VoiceButton.Play, "1:02:05", bars = emptyList())
    }

    @Test
    fun voiceNotes() = rule.captureZap("VoiceNote", all) { Notes() }

    @Test
    fun voiceNotesRightToLeft() = rule.captureZap("VoiceNote-rtl", setOf(Variant.Dark)) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) { Notes() }
    }

    @Test
    fun onTheWay() = rule.captureZap("VoiceNote-states", both) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Note(false, VoiceButton.Download, "0:42", unplayed = true)
            Note(false, VoiceButton.Busy(0.6f), "0:42")
            Note(false, VoiceButton.Retry, "No longer available")
            Note(true, VoiceButton.Busy(null, turning = false), "Waiting")
        }
    }

    @Test
    fun audioFile() = rule.captureZap("AudioFile", all) {
        MessageBubble(false, BubblePosition.Single, Modifier.padding(12.dp), metaInContent = true) {
            AudioContent("Audio", { 0.3f }, VoiceButton.Pause, "1:12", "3.4 MB", {}, {}, { BubbleMeta("12:47") })
        }
    }

    @Test
    fun recordingPanel() = rule.captureZap("VoiceRec", all) {
        RecordingPanel("0:23", levels, recording = true, canResume = true, preview = null, RecordingActions())
    }

    @Test
    fun recordingPanelPaused() = rule.captureZap("VoiceRec-paused", both) {
        val heard = PreviewLook(playing = true) { 0.4f }
        RecordingPanel("0:23", levels, recording = false, canResume = true, preview = heard, RecordingActions())
    }

    @Test
    fun holdingTheMic() = rule.captureZap("HoldMic", all) {
        Column(Modifier.fillMaxWidth().padding(top = 24.dp)) {
            Row(Modifier.fillMaxWidth().padding(end = 12.dp), Arrangement.End) { HoldLock({ 0.2f }) }
            Box(Modifier.height(16.dp))
            ComposerPill(
                TextFieldValue(""),
                {},
                null,
                {},
                {},
                cover = { HoldStrip("0:04", { 0.3f }) }
            ) { MorphingActionButton(hasText = false, onSend = { true }, micScale = 1.3f) }
        }
    }

    @Test
    fun thePanelsButtons() {
        val done = mutableListOf<String>()
        val actions = RecordingActions(
            { done += "discard" },
            { done += "preview" },
            { done += "pause" },
            { done += "resume" },
            { done += "send" }
        )
        rule.setContent {
            ZapTheme(source = SchemeSource.Preview) {
                Column {
                    RecordingPanel("0:23", levels, recording = true, canResume = true, preview = null, actions)
                }
            }
        }
        rule.onNodeWithContentDescription("Play recording").assertIsNotEnabled()
        for (label in listOf("Discard recording", "Pause recording", "Send voice message")) {
            rule.onNodeWithContentDescription(label).assertIsEnabled().performClick()
        }
        assertEquals(listOf("discard", "pause", "send"), done)
    }

    /** Fifteen minutes: heard, sent or discarded, and not longer. */
    @Test
    fun aFullOneDoesNotGoOn() {
        val done = mutableListOf<String>()
        rule.setContent {
            ZapTheme(source = SchemeSource.Preview) {
                RecordingPanel(
                    "15:00",
                    levels,
                    recording = false,
                    canResume = false,
                    preview = null,
                    RecordingActions(onPreview = { done += "preview" })
                )
            }
        }
        rule.onNodeWithContentDescription("Continue recording").assertIsNotEnabled()
        rule.onNodeWithContentDescription("Play recording").assertIsEnabled().performClick()
        assertEquals(listOf("preview"), done)
    }
}
