package com.xenostar.zapfast.feature.conversation

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertContentDescriptionContains
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeRight
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.data.PhoneHistory
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme
import com.xenostar.zapfast.core.model.MessageContent
import com.xenostar.zapfast.core.model.Writable
import com.xenostar.zapfast.core.samples.SampleConversations
import kotlinx.coroutines.runBlocking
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

    /**
     * Found on the phone (change 018): a day's first message brings its date pill, two new items; the list still
     * follows to it when the owner was at the newest.
     */
    @Test
    fun followsAMessageThatBringsADatePill() {
        val listState = LazyListState()
        // Longer than the screen, so the list can hold a position.
        val first = SampleConversations.mayaMessages.last()
        val day = (0 until 30).map { first.copy(id = "n$it", timeMs = first.timeMs - (30 - it) * 60_000L) }
        val long = SampleConversations.mayaConversation.copy(messages = day)
        var conversation by mutableStateOf(long)
        rule.setContent {
            ZapTheme {
                SampleConversationScreen(
                    mayaState.copy(items = sampleItems(conversation, false)),
                    listState = listState
                )
            }
        }
        rule.waitForIdle()
        assertEquals(0, listState.firstVisibleItemIndex)
        val last = day.last()
        val nextDay = last.copy(
            id = "m7",
            fromMe = false,
            timeMs = last.timeMs + 24 * 60 * 60 * 1000L,
            content = MessageContent.Text("Morning!")
        )
        conversation = conversation.copy(messages = day + nextDay)
        rule.waitForIdle()
        assertEquals(0, listState.firstVisibleItemIndex)
        rule.onNodeWithContentDescription("Morning!", substring = true).assertIsDisplayed()
    }

    /**
     * Found on the phone (change 019): back from the viewer, the list went to the newest message instead of keeping
     * the owner's place, because the opening position ran again.
     */
    @Test
    fun keepsItsPlaceWhenComingBack() {
        val restore = StateRestorationTester(rule)
        val first = SampleConversations.mayaMessages.last()
        val day = (0 until 30).map { first.copy(id = "n$it", timeMs = first.timeMs - (30 - it) * 60_000L) }
        val items = sampleItems(SampleConversations.mayaConversation.copy(messages = day), false)
        var listState: LazyListState? = null
        restore.setContent {
            ZapTheme {
                val state = rememberLazyListState().also { listState = it }
                SampleConversationScreen(mayaState.copy(items = items), listState = state)
            }
        }
        rule.waitForIdle()
        rule.runOnIdle { runBlocking { listState!!.scrollToItem(PLACE) } }
        rule.waitForIdle()
        restore.emulateSavedInstanceStateRestore()
        rule.waitForIdle()
        assertEquals(PLACE, listState!!.firstVisibleItemIndex)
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

    private val incomingWords = "Sounds great, see you at 7 at the trailhead, 12:48"

    /** AC-7: a swipe on a bubble docks the reply. */
    @Test
    fun swipeDocksReply() {
        val replies = mutableListOf<String>()
        rule.setContent {
            ZapTheme {
                SampleConversationScreen(mayaState, bubbleActions = BubbleActions(onReply = { replies += it.id }))
            }
        }
        rule.onNodeWithContentDescription(incomingWords).performTouchInput { swipeRight(durationMillis = 400) }
        rule.waitForIdle()
        assertEquals(listOf("m6"), replies)
    }

    @Test
    fun menuReply() {
        val replies = mutableListOf<String>()
        rule.setContent {
            ZapTheme {
                SampleConversationScreen(mayaState, bubbleActions = BubbleActions(onReply = { replies += it.id }))
            }
        }
        val bubble = rule.onNodeWithContentDescription(incomingWords)
        val reply = bubble.fetchSemanticsNode().config[SemanticsActions.CustomActions].single { it.label == "Reply" }
        rule.runOnUiThread { reply.action() }
        bubble.performSemanticsAction(SemanticsActions.OnLongClick)
        rule.onNodeWithText("Reply").performClick()
        assertEquals(listOf("m6", "m6"), replies)
    }

    /** AC-7: no reply on a deleted message or on the owner's pending or failed ones. */
    @Test
    fun noReplyOnDeletedPendingFailedSystem() {
        val deleted = SampleConversations.mayaMessages.map {
            if (it.id == "m5") it.copy(content = MessageContent.Deleted) else it
        }
        val conversation = SampleConversations.mayaConversation.copy(messages = deleted + SampleConversations.ownSends)
        rule.setContent {
            ZapTheme { SampleConversationScreen(mayaState.copy(items = sampleItems(conversation, false))) }
        }
        for (words in listOf("On my way", "And the map")) {
            val node = rule.onNodeWithContentDescription(words, substring = true).fetchSemanticsNode().config
            assertFalse(words, node.getOrNull(SemanticsActions.CustomActions).orEmpty().any { it.label == "Reply" })
            assertFalse(words, SemanticsActions.OnLongClick in node)
        }
        val gone = rule.onNodeWithContentDescription("deleted", substring = true).fetchSemanticsNode().config
        assertFalse(gone.getOrNull(SemanticsActions.CustomActions).orEmpty().any { it.label == "Reply" })
    }

    /** AC-13: the link card opens its link, by tap and by TalkBack's action. */
    @Test
    fun cardTapOpensLink() {
        val opened = mutableListOf<String>()
        val conversation = SampleConversations.mayaConversation.copy(
            messages = SampleConversations.mayaMessagesWithCard
        )
        rule.setContent {
            ZapTheme {
                SampleConversationScreen(
                    mayaState.copy(items = sampleItems(conversation, false)),
                    bubbleActions = BubbleActions(onOpenLink = { opened += it })
                )
            }
        }
        val bubble = rule.onNodeWithContentDescription("trails.example.org/eagle-ridge", substring = true)
        bubble.performTouchInput { click(Offset(centerX, top + 40f)) }
        val open = bubble.fetchSemanticsNode().config[SemanticsActions.CustomActions].single { it.label == "Open link" }
        rule.runOnUiThread { open.action() }
        assertEquals(List(2) { SampleConversations.trailCard.url }, opened)
    }

    /** AC-17: what TalkBack reads for a waiting and a failed message, and the actions it offers. */
    @Test
    fun talkBackWords() {
        val conversation = SampleConversations.mayaConversation.copy(
            messages = SampleConversations.mayaMessages + SampleConversations.ownSends
        )
        val state = mayaState.copy(
            items = sampleItems(conversation, false, sends = SendState(waiting = SampleConversations.mayaWaiting))
        )
        rule.setContent { ZapTheme { SampleConversationScreen(state) } }
        rule.onNodeWithContentDescription("Bringing snacks", substring = true)
            .assertContentDescriptionContains("Waiting for connection", substring = true)
        val failed = rule.onNodeWithContentDescription("And the map", substring = true)
        failed.assertContentDescriptionContains("Not sent, Double tap to try again.", substring = true)
        assertEquals("Try again", failed.fetchSemanticsNode().config[SemanticsActions.OnClick].label)
    }

    /** Review finding: Edit is decided when the menu opens, so a message past its window shows no Edit. */
    @Test
    fun menuAsksEditWhenOpened() {
        val state = mayaState.copy(
            items = sampleItems(SampleConversations.mayaConversation, false, sends = SendState(editable = { true }))
        )
        rule.setContent {
            ZapTheme { SampleConversationScreen(state, bubbleActions = BubbleActions(canEdit = { false })) }
        }
        rule.onNodeWithContentDescription("Yes, dry all weekend. Perfect timing", substring = true)
            .performSemanticsAction(SemanticsActions.OnLongClick)
        rule.onNodeWithText("Reply").assertExists()
        rule.onNodeWithText("Edit").assertDoesNotExist()
    }

    /** AC-8: Edit only for an editable message. */
    @Test
    fun menuEditOnlyWhenEditable() {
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

    /** AC-6: a tap on a failed text tries it again. */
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

    private companion object {
        const val PLACE = 12
    }
}
