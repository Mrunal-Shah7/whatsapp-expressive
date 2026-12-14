package com.xenostar.zapfast.feature.conversation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertContentDescriptionContains
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.data.PhoneHistory
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme
import com.xenostar.zapfast.core.model.Writable
import com.xenostar.zapfast.core.testing.SampleConversations
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** AC-1, AC-6, AC-16, AC-18 (spec 016): the screen's controls and what TalkBack reads. */
@RunWith(AndroidJUnit4::class)
class ConversationScreenTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun composerAndBarActions() {
        var backs = 0
        rule.setContent { ZapTheme { SampleConversationScreen(mayaState, onBack = { backs++ }) } }
        rule.onNodeWithText("Maya Rodriguez").assertExists()
        rule.onNodeWithText("online").assertExists()
        rule.onNodeWithContentDescription("Back").performClick()
        assertEquals(1, backs)
        rule.onNodeWithText("Message", useUnmergedTree = true).assertExists()
        rule.onNodeWithContentDescription("Video call").assertDoesNotExist()
        rule.onNodeWithContentDescription("Voice call").assertDoesNotExist()
    }

    /** AC-1 (change 018): a writable chat has a field; the mic reads as unavailable and takes nothing. */
    @Test
    fun writableChatShowsFieldAndInertMic() {
        val typed = mutableListOf<String>()
        rule.setContent {
            ZapTheme {
                SampleConversationScreen(
                    mayaState,
                    composerCallbacks = ComposerCallbacks(onValueChange = {
                        typed +=
                            it.text
                    })
                )
            }
        }
        rule.onNode(hasSetTextAction()).performTextInput("Hi")
        assertEquals(listOf("Hi"), typed)
        val mic = rule.onNodeWithContentDescription("Record voice message").fetchSemanticsNode().config
        assertEquals("unavailable", mic[SemanticsProperties.StateDescription])
        rule.onNodeWithContentDescription("Emoji").assertDoesNotExist()
        rule.onNodeWithContentDescription("Attach").assertDoesNotExist()
    }

    /** AC-14: where the owner cannot write, one line says why, and bubbles take no reply. */
    @Test
    fun notWritableLinePerKind() {
        var writable by mutableStateOf(Writable.AdminsOnly)
        rule.setContent { ZapTheme { SampleConversationScreen(mayaState, composer = ComposerUi(writable = writable)) } }
        rule.onNodeWithText("Only admins can send messages.").assertExists()
        rule.onNode(hasSetTextAction()).assertDoesNotExist()
        for ((kind, words) in listOf(
            Writable.Left to "You're no longer in this group.",
            Writable.Broadcast to "You can't send to this chat from ZapFast.",
            Writable.Blocked to "You blocked this contact."
        )) {
            writable = kind
            rule.waitForIdle()
            rule.onNodeWithText(words).assertExists()
        }
    }

    @Test
    fun notWritableHasNoGestures() {
        val state = mayaState.copy(
            items = sampleItems(
                SampleConversations.mayaConversation,
                false,
                sends = SendState(writable = Writable.Left)
            )
        )
        rule.setContent {
            ZapTheme { SampleConversationScreen(state, composer = ComposerUi(writable = Writable.Left)) }
        }
        val node = rule.onNodeWithContentDescription("Sounds great, see you at 7 at the trailhead, 12:48")
            .fetchSemanticsNode().config
        assertFalse(SemanticsActions.CustomActions in node)
        assertFalse(SemanticsActions.OnLongClick in node)
    }

    /** AC-7: the Reply action and the menu's Reply reach the view model; Edit only for an editable message. */
    @Test
    fun menuReplyAndEditOnlyWhenEditable() {
        val replies = mutableListOf<String>()
        val edits = mutableListOf<String>()
        val state = mayaState.copy(
            items = sampleItems(
                SampleConversations.mayaConversation,
                false,
                sends = SendState(editable = { it.id == "m3" })
            )
        )
        rule.setContent {
            ZapTheme {
                SampleConversationScreen(
                    state,
                    bubbleActions = BubbleActions(onReply = { replies += it.id }, onEdit = { edits += it.id })
                )
            }
        }
        val incoming = rule.onNodeWithContentDescription("Sounds great, see you at 7 at the trailhead, 12:48")
        incoming.performSemanticsAction(SemanticsActions.OnLongClick)
        rule.onNodeWithText("Edit").assertDoesNotExist()
        rule.onNodeWithText("Reply").performClick()
        assertEquals(listOf("m6"), replies)
        rule.onNodeWithContentDescription("Yes, dry all weekend. Perfect timing", substring = true)
            .performSemanticsAction(SemanticsActions.OnLongClick)
        rule.onNodeWithText("Edit").performClick()
        assertEquals(listOf("m3"), edits)
    }

    /** AC-6: a failed text reads "Not sent" and a tap tries it again. */
    @Test
    fun failedTextTapRetries() {
        val retried = mutableListOf<String>()
        val conversation = SampleConversations.mayaConversation.copy(
            messages = SampleConversations.mayaMessages + SampleConversations.ownSends
        )
        val state = mayaState.copy(
            items = sampleItems(conversation, false, sends = SendState(waiting = SampleConversations.mayaWaiting))
        )
        rule.setContent {
            ZapTheme { SampleConversationScreen(state, bubbleActions = BubbleActions(onRetry = { retried += it.id })) }
        }
        rule.onNodeWithContentDescription("And the map", substring = true)
            .assertContentDescriptionContains("Not sent, Double tap to try again.", substring = true)
            .performClick()
        assertEquals(listOf("m9"), retried)
        rule.onNodeWithContentDescription("Bringing snacks", substring = true)
            .assertContentDescriptionContains("Waiting for connection", substring = true)
    }

    @Test
    fun bubblesReadAsOneItem() {
        rule.setContent { ZapTheme { SampleConversationScreen(mayaState) } }
        rule.onNodeWithContentDescription("Sounds great, see you at 7 at the trailhead, 12:48").assertExists()
        rule.onNodeWithContentDescription("Yes, dry all weekend. Perfect timing", substring = true).assertExists()
        rule.onNodeWithContentDescription("12:40, Read", substring = true).assertExists()
    }

    @Test
    fun tryAgainAsksAgain() {
        var tries = 0
        val conversation = SampleConversations.mayaConversation.copy(
            archiveComplete = true,
            phone = PhoneHistory.NoAnswer
        )
        rule.setContent {
            ZapTheme {
                SampleConversationScreen(mayaState.copy(items = sampleItems(conversation, false)), onTryAgain = {
                    tries++
                })
            }
        }
        rule.onNodeWithText("Try again").performClick()
        assertEquals(1, tries)
    }

    @Test
    fun mentionShowsTheName() {
        // Without the typing bubble: its dots animate for ever, so the test clock would never be idle.
        val still = groupState.copy(items = groupState.items.filterNot { it is ConvItem.Typing })
        rule.setContent { ZapTheme { SampleConversationScreen(still) } }
        rule.onNodeWithContentDescription("@You can you bring the spare poles?", substring = true).assertExists()
    }
}
