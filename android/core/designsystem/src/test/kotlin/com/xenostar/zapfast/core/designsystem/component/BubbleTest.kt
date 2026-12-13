package com.xenostar.zapfast.core.designsystem.component

import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.designsystem.haptics.RecordingHaptics
import com.xenostar.zapfast.core.designsystem.shape.BubblePosition
import com.xenostar.zapfast.core.designsystem.theme.SchemeSource
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme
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

    private companion object {
        const val STEPS = 8
    }
}
