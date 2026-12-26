package com.xenostar.zapfast.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.designsystem.shape.BubblePosition
import com.xenostar.zapfast.core.testing.Variant
import com.xenostar.zapfast.core.testing.captureZap
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private val both = setOf(Variant.Dark, Variant.Light)
private val all = setOf(Variant.Dark, Variant.Light, Variant.Amoled, Variant.DarkLargeFont)

/** Sample texts from the Conv design (DESIGN §12). */
private val runTexts = listOf("Are we still on for Saturday?", "The forecast looks clear", "Bringing the map")

@Composable
private fun SampleQuote() {
    Column(
        Modifier
            .padding(bottom = 6.dp)
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.3f), RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text("Maya Rodriguez", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
        Text("Did you see the trail conditions update?", style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun Run(outgoing: Boolean) {
    Column(Modifier.padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        MessageBubble(outgoing, BubblePosition.Single, meta = { BubbleMeta("9:10", ticks = tick(outgoing)) }) {
            Text("Morning!")
        }
        runTexts.forEachIndexed { i, text ->
            val position =
                when (i) {
                    0 -> BubblePosition.First
                    runTexts.lastIndex -> BubblePosition.Last
                    else -> BubblePosition.Middle
                }
            MessageBubble(outgoing, position, Modifier.padding(top = if (i == 0) 5.dp else 0.dp), meta = {
                BubbleMeta("9:12", ticks = tick(outgoing))
            }) { Text(text) }
        }
    }
}

private fun tick(outgoing: Boolean) = if (outgoing) MessageTicks.Read else MessageTicks.None

/** AC-16 (spec 005): the bubble, composer, mic↔send button and waveform, with DESIGN §12's sample data. */
@RunWith(AndroidJUnit4::class)
class ComponentScreenshotsB {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun bubbleDefault() = rule.captureZap("Bubble", all + Variant.DarkRtl) {
        MessageBubble(
            outgoing = true,
            position = BubblePosition.Single,
            modifier = Modifier.padding(vertical = 12.dp),
            quote = { SampleQuote() },
            meta = { BubbleMeta("12:40", ticks = MessageTicks.Read) },
            reactions = { ReactionPill(listOf("❤️"), "1") }
        ) { Text("Yes, dry all weekend. Perfect timing") }
    }

    @Test
    fun bubblesIncoming() = rule.captureZap("Bubbles-incoming", both) { Run(outgoing = false) }

    @Test
    fun bubblesOutgoing() = rule.captureZap("Bubbles-outgoing", both) { Run(outgoing = true) }

    @Test
    fun bubbleMidSwipeDark() = midSwipe(Variant.Dark)

    @Test
    fun bubbleMidSwipeLight() = midSwipe(Variant.Light)

    // A held drag cannot be repeated on one composition, so each look is its own test.
    private fun midSwipe(variant: Variant) = rule.captureZap(
        "Bubble-swipe",
        setOf(variant),
        before = {
            mainClock.autoAdvance = false
            onNodeWithTag(BUBBLE_TAG, useUnmergedTree = true).performTouchInput {
                down(center)
                moveBy(Offset(viewConfiguration.touchSlop, 0f))
                repeat(8) { moveBy(Offset(12.dp.toPx(), 0f)) }
            }
            mainClock.advanceTimeBy(100)
        }
    ) {
        MessageBubble(false, BubblePosition.Single, Modifier.padding(vertical = 12.dp), meta = {
            BubbleMeta("12:48")
        }) {
            Text("Sounds great, see you at 7 at the trailhead")
        }
    }

    /** A sheet is a window of its own, which takes no text size or direction from a test: its content does. */
    @Test
    fun attachSheet() = rule.captureZap("AttachSheetContent", setOf(Variant.DarkLargeFont, Variant.DarkRtl)) {
        Column { AttachSheetContent(AttachPage.Share, AttachActions(hd = true)) {} }
    }

    @Test
    fun composerEmpty() = rule.captureZap("Composer", all) {
        ComposerPill(TextFieldValue(""), {}, {}, {}, {}) { MorphingActionButton(hasText = false, onSend = { true }) }
    }

    @Test
    fun composerWithText() = rule.captureZap("Composer-text", both + Variant.DarkRtl) {
        ComposerPill(TextFieldValue("See you at 7"), {}, {}, {}, {}) {
            MorphingActionButton(hasText = true, onSend = { true })
        }
    }

    @Test
    fun composerSixLines() = rule.captureZap("Composer-sixlines", both) {
        ComposerPill(TextFieldValue((1..8).joinToString("\n") { "Packing list item $it" }), {}, {}, {}, {}) {
            MorphingActionButton(hasText = true, onSend = { true })
        }
    }

    @Test
    fun composerWithReply() = rule.captureZap("Composer-reply", both) {
        ComposerPill(
            TextFieldValue(""),
            {},
            {},
            {},
            {},
            replyCard = { Column(Modifier.padding(12.dp)) { SampleQuote() } }
        ) { MorphingActionButton(hasText = false, onSend = { true }) }
    }

    @Test
    fun micAndSend() = rule.captureZap("MicSend", all) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            MorphingActionButton(hasText = false, onSend = { true })
            MorphingActionButton(hasText = true, onSend = { true })
        }
    }

    @Test
    fun waveforms() = rule.captureZap("Waveform", all) {
        val levels = List(60) { ((it * 37) % 17) / 16f }
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            WaveformSeekBar(emptyList(), { 0f }, {}, "0:00")
            WaveformSeekBar(levels, { 0.5f }, {}, "0:21")
            WaveformSeekBar(levels, { 1f }, {}, "0:42")
        }
    }
}
