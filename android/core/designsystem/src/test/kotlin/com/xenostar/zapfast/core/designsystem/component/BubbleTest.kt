package com.xenostar.zapfast.core.designsystem.component

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.designsystem.shape.BubblePosition
import com.xenostar.zapfast.core.designsystem.theme.SchemeSource
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme
import com.xenostar.zapfast.core.model.markup.parseMarkup
import com.xenostar.zapfast.core.testing.RecordingHaptics
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** AC-12 and AC-13 (spec 005): swipe to reply (64 dp of finger travel) and long press. */
@RunWith(AndroidJUnit4::class)
class BubbleTest {
    @get:Rule
    val rule = createComposeRule()

    private val haptics = RecordingHaptics()
    private var replies = 0
    private var longPresses = 0

    private fun show() = rule.setContent {
        ZapTheme(source = SchemeSource.Preview) {
            CompositionLocalProvider(LocalHapticFeedback provides haptics) {
                MessageBubble(
                    outgoing = false,
                    position = BubblePosition.Single,
                    onReply = { replies++ },
                    onLongPress = { longPresses++ }
                ) { Text("Sounds great, see you at 7 at the trailhead") }
            }
        }
    }

    /** A finger drag towards the end side: past the touch slop, then [dp] more. */
    private fun drag(dp: Float) {
        val bubble = rule.onNodeWithTag(BUBBLE_TAG, useUnmergedTree = true)
        val startLeft = bubble.fetchSemanticsNode().boundsInRoot.left
        bubble.performTouchInput {
            down(center)
            moveBy(Offset(viewConfiguration.touchSlop, 0f))
            val step = dp * density / STEPS
            repeat(STEPS) { moveBy(Offset(step, 0f)) }
            up()
        }
        rule.waitForIdle()
        // Either way, the bubble springs back.
        assertEquals(startLeft, bubble.fetchSemanticsNode().boundsInRoot.left, 1f)
    }

    @Test
    fun aShortSwipeDoesNothingAndALongOneReplies() {
        show()
        drag(40f)
        assertEquals(0, replies)
        assertEquals(emptyList<HapticFeedbackType>(), haptics.played)
        drag(80f)
        assertEquals(1, replies)
        assertEquals(listOf(HapticFeedbackType.GestureThresholdActivate), haptics.played)
    }

    /** A reused bubble (a recycled list item) must reply with the callback it was last given, not its first. */
    @Test
    fun aSwipeUsesTheLatestCallbacks() {
        var message by mutableStateOf("first")
        val repliedTo = mutableListOf<String>()
        rule.setContent {
            ZapTheme(source = SchemeSource.Preview) {
                CompositionLocalProvider(LocalHapticFeedback provides haptics) {
                    val current = message
                    MessageBubble(
                        outgoing = false,
                        position = BubblePosition.Single,
                        onReply = { repliedTo += current }
                    ) { Text(current) }
                }
            }
        }
        // A first touch starts the gesture handler; a short swipe does not reply.
        drag(40f)
        message = "second"
        rule.waitForIdle()
        drag(80f)
        assertEquals(listOf("second"), repliedTo)
    }

    @Test
    fun replyIsAnAccessibilityActionToo() {
        show()
        val actions = rule.onNodeWithTag(
            BUBBLE_TAG,
            useUnmergedTree = true
        ).fetchSemanticsNode().config[SemanticsActions.CustomActions]
        assertEquals(listOf("Reply"), actions.map { it.label })
        actions.single().action()
        assertEquals(1, replies)
    }

    @Test
    fun aLongPressPlaysOneHapticAndCallsOnce() {
        show()
        rule.onNodeWithTag(BUBBLE_TAG, useUnmergedTree = true).performTouchInput { longClick() }
        rule.waitForIdle()
        assertEquals(1, longPresses)
        assertEquals(listOf(HapticFeedbackType.LongPress), haptics.played)
    }

    /** Change 016: a bubble that is not interactive neither replies, long-presses nor offers the Reply action. */
    @Test
    fun notInteractiveHasNoGestures() {
        rule.setContent {
            ZapTheme(source = SchemeSource.Preview) {
                CompositionLocalProvider(LocalHapticFeedback provides haptics) {
                    MessageBubble(
                        outgoing = false,
                        position = BubblePosition.Single,
                        onReply = { replies++ },
                        onLongPress = { longPresses++ },
                        interactive = false
                    ) { Text("Sounds great, see you at 7 at the trailhead") }
                }
            }
        }
        val bubble = rule.onNodeWithTag(BUBBLE_TAG, useUnmergedTree = true)
        bubble.performTouchInput { longClick() }
        bubble.performTouchInput {
            down(center)
            repeat(STEPS) { moveBy(Offset(30f * density, 0f)) }
            up()
        }
        rule.waitForIdle()
        assertEquals(0, replies)
        assertEquals(0, longPresses)
        assertEquals(emptyList<HapticFeedbackType>(), haptics.played)
        assertEquals(false, SemanticsActions.CustomActions in bubble.fetchSemanticsNode().config)
    }

    private var opened = 0
    private var quoted = 0
    private var reacted = 0
    private var carded = 0

    /** A bubble with everything that takes a tap of its own (change 022). */
    private fun showFull(replyable: Boolean = true, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) =
        rule.setContent {
            ZapTheme(source = SchemeSource.Preview) {
                CompositionLocalProvider(
                    LocalHapticFeedback provides haptics,
                    LocalUriHandler provides object : UriHandler {
                        override fun openUri(uri: String) {
                            opened++
                        }
                    }
                ) {
                    MessageBubble(
                        outgoing = false,
                        position = BubblePosition.Single,
                        modifier = modifier,
                        onReply = { replies++ },
                        onLongPress = { longPresses++ },
                        replyable = replyable,
                        selectable = true,
                        onClick = onClick,
                        quote = { QuoteBlock("Maya", "the quote", onClick = { quoted++ }) },
                        reactions = { ReactionPill(listOf("❤️"), "2", onClick = { reacted++ }) }
                    ) {
                        Column {
                            LinkCardBlock("the card", null, "example.org", null, { carded++ })
                            Text(markupText(parseMarkup("https://example.org"), Color.Blue, Color.Gray))
                        }
                    }
                }
            }
        }

    private val parts = listOf("the quote", "the card", "https://example.org", "2")

    private fun part(text: String) = rule.onNodeWithText(text, useUnmergedTree = true)

    /** The bubble is selected wherever the finger rests, and what is under it is not tapped as well. */
    @Test
    fun aLongPressOnAnythingInTheBubbleSelects() {
        showFull()
        parts.forEachIndexed { index, text ->
            part(text).performTouchInput { longClick() }
            rule.waitForIdle()
            assertEquals(text, index + 1, longPresses)
        }
        assertEquals(listOf(0, 0, 0, 0, 0), listOf(opened, quoted, reacted, carded, replies))
        assertEquals(List(parts.size) { HapticFeedbackType.LongPress }, haptics.played)
    }

    /** Review of change 022: the finger that stops a moving list, and rests there, selects nothing. */
    @Test
    fun aFingerThatStopsTheListSelectsNothing() {
        // As the list does while it moves: it takes the touch before the bubble sees it.
        showFull(
            modifier = Modifier.pointerInput(Unit) {
                awaitEachGesture { awaitFirstDown(pass = PointerEventPass.Initial).consume() }
            }
        )
        part("the card").performTouchInput { longClick() }
        rule.waitForIdle()
        assertEquals(0, longPresses)
    }

    @Test
    fun aTapStillReachesWhatIsUnderIt() {
        showFull()
        parts.forEach { part(it).performTouchInput { click() } }
        rule.waitForIdle()
        assertEquals(listOf(1, 1, 1, 1, 0), listOf(opened, quoted, reacted, carded, longPresses))
    }

    @Test
    fun aSwipeThatStartsAfterAPauseReplies() {
        showFull()
        part("the quote").performTouchInput {
            down(center)
            advanceEventTime(viewConfiguration.longPressTimeoutMillis / 2)
            moveBy(Offset(viewConfiguration.touchSlop + 1f, 0f))
            repeat(STEPS) { moveBy(Offset(80f * density / STEPS, 0f)) }
            advanceEventTime(viewConfiguration.longPressTimeoutMillis)
            up()
        }
        rule.waitForIdle()
        assertEquals(1, replies)
        assertEquals(0, longPresses)
    }

    /** A message that cannot be replied to, such as one in a chat the owner left, can still be selected. */
    @Test
    fun selectableWithoutReply() {
        showFull(replyable = false)
        rule.onNodeWithTag(BUBBLE_TAG, useUnmergedTree = true).performTouchInput { longClick() }
        rule.waitForIdle()
        assertEquals(1, longPresses)
        drag(80f)
        assertEquals(0, replies)
    }

    @Test
    fun aTapOnTheBubbleItself() {
        var taps = 0
        showFull(onClick = { taps++ })
        rule.onNodeWithTag(BUBBLE_TAG, useUnmergedTree = true).performTouchInput { click(centerRight - Offset(4f, 0f)) }
        rule.waitForIdle()
        assertEquals(1, taps)
    }

    private companion object {
        const val STEPS = 8
    }
}
