package com.xenostar.zapfast.feature.conversation.voice

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme
import com.xenostar.zapfast.feature.conversation.ComposerUi
import com.xenostar.zapfast.feature.conversation.ComposerUi.Mode
import com.xenostar.zapfast.feature.conversation.SampleConversationScreen
import com.xenostar.zapfast.feature.conversation.mayaState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** AC-10 to AC-12, AC-15 and AC-22 (spec 029): a finger on the mic of the real screen, which changes under it. */
@RunWith(AndroidJUnit4::class)
class HoldToRecordTest {
    @get:Rule
    val rule = createComposeRule()

    private var recording by mutableStateOf<RecordingUi>(RecordingUi.None)
    private var question by mutableStateOf<Question?>(null)
    private val events = mutableListOf<HoldEvent>()
    private val panel = mutableListOf<PanelAction>()
    private val answers = mutableListOf<Boolean>()
    private var leaves = 0

    /** As the controller does: the strip as soon as it records, the panel once it is locked. */
    private fun on(event: HoldEvent) {
        events += event
        recording = when (event) {
            HoldEvent.Down, is HoldEvent.Moved -> RecordingUi.Held(4_000)
            HoldEvent.Locked -> locked
            else -> RecordingUi.None
        }
    }

    private val locked = RecordingUi.Panel(
        23_000,
        List(20) {
            0.5f
        },
        recording = true,
        canResume = true,
        preview = null
    )

    private fun show(direction: LayoutDirection = LayoutDirection.Ltr, composer: ComposerUi = ComposerUi()) =
        rule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides direction) {
                ZapTheme {
                    SampleConversationScreen(
                        mayaState,
                        composer = composer,
                        recording = recording,
                        question = question,
                        recordingCallbacks =
                            RecordingCallbacks(::on, { panel += it }, { answers += it }, { leaves++ })
                    )
                }
            }
        }

    private val mic: SemanticsNodeInteraction get() = rule.onNodeWithContentDescription("Record voice message")

    private fun touch(act: TouchInjectionScope.() -> Unit) {
        mic.performTouchInput(act)
        rule.waitForIdle()
    }

    /** In steps, as a finger moves; a lock or a cancel on the way takes the mic from under it. */
    private fun slide(x: Float, y: Float) = repeat(STEPS) {
        if (ends.isEmpty()) touch { moveBy(Offset(x / STEPS, y / STEPS)) }
    }

    private val ends: List<HoldEvent> get() = events.filter { it != HoldEvent.Down && it !is HoldEvent.Moved }

    private fun dp(value: Int) = value * rule.density.density

    @Test
    fun releaseSends() {
        show()
        touch { down(center) }
        assertEquals("at once", listOf<HoldEvent>(HoldEvent.Down), events)
        rule.onNodeWithText("0:04").assertIsDisplayed()
        rule.onNodeWithText("Slide to cancel", substring = true).assertIsDisplayed()
        slide(dp(-20), dp(-10))
        touch { up() }
        assertEquals(listOf<HoldEvent>(HoldEvent.Released), ends)
    }

    @Test
    fun slidingLeftCancels() {
        show()
        touch { down(center) }
        slide(dp(-60), 0f)
        assertEquals("not yet", emptyList<HoldEvent>(), ends)
        val way = events.filterIsInstance<HoldEvent.Moved>()
        assertEquals("it only grows", way.map { it.cancel }.sorted(), way.map { it.cancel })
        slide(dp(-90), 0f)
        assertEquals(listOf<HoldEvent>(HoldEvent.Cancelled), ends)
    }

    @Test
    fun slidingUpLocks() {
        show()
        touch { down(center) }
        slide(dp(-15), dp(-90))
        assertEquals(listOf<HoldEvent>(HoldEvent.Locked), ends)
        // The finger lifts where the mic was.
        rule.onRoot().performTouchInput { up() }
        assertEquals("and sends nothing", listOf<HoldEvent>(HoldEvent.Locked), ends)
        rule.onNodeWithText("0:23").assertIsDisplayed()
        rule.onNodeWithText("Hands-free").assertIsDisplayed()
        rule.onNodeWithContentDescription("Pause recording").performClick()
        rule.onNodeWithContentDescription("Send voice message").performClick()
        assertEquals(listOf(PanelAction.Pause, PanelAction.Send), panel)
    }

    @Test
    fun rightToLeftCancelsToTheRight() {
        show(LayoutDirection.Rtl)
        touch { down(center) }
        slide(dp(150), 0f)
        assertEquals(listOf<HoldEvent>(HoldEvent.Cancelled), ends)
    }

    /** Taken away by the system: it is not a lift, and sends nothing. */
    @Test
    fun aLostTouchLocks() {
        show()
        touch { down(center) }
        touch { cancel() }
        assertEquals(listOf<HoldEvent>(HoldEvent.Locked), ends)
    }

    @Test
    fun aClickLocksWithTalkBack() {
        show()
        mic.performSemanticsAction(SemanticsActions.OnClick)
        rule.waitForIdle()
        assertEquals(listOf(HoldEvent.Down, HoldEvent.Locked), events)
        rule.onNodeWithText("Hands-free").assertIsDisplayed()
    }

    @Test
    fun theReplyStaysOverThePanel() {
        recording = locked
        show(composer = ComposerUi(mode = Mode.Reply("m6", "Maya", "Sounds great")))
        rule.onNodeWithText("Replying to Maya").assertIsDisplayed()
        rule.onNodeWithText("Hands-free").assertIsDisplayed()
    }

    @Test
    fun backAsks() {
        recording = locked
        show()
        rule.waitForIdle()
        Espresso.pressBack()
        rule.waitForIdle()
        assertEquals(1, leaves)
        question = Question(goesOn = true, leaves = true)
        rule.waitForIdle()
        rule.onNodeWithText("Discard voice message?").assertIsDisplayed()
        rule.onNodeWithText("Keep recording").performClick()
        rule.onNodeWithText("Discard").performClick()
        assertTrue("$answers", answers == listOf(false, true))
    }

    private companion object {
        const val STEPS = 10
    }
}
