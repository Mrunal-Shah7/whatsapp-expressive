package com.xenostar.zapfast.feature.conversation

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertContentDescriptionContains
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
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
import org.junit.Assert.assertTrue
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

    /** Where the owner cannot write nothing is replied to; messages can still be selected (spec 022). */
    @Test
    fun notWritableHasNoReply() {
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
        assertEquals(listOf("Forward", "Delete"), node[SemanticsActions.CustomActions].map { it.label })
        assertTrue(SemanticsActions.OnLongClick in node)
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
            assertTrue("$words can still be selected", SemanticsActions.OnLongClick in node)
        }
        val gone = rule.onNodeWithContentDescription("deleted", substring = true).fetchSemanticsNode().config
        assertFalse(gone.getOrNull(SemanticsActions.CustomActions).orEmpty().any { it.label == "Reply" })
        assertFalse(SemanticsActions.OnLongClick in gone)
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
            messages = SampleConversations.mayaMessages.take(2),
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

    private val selected = SelectionUi(
        setOf("m6"),
        setOf(
            SelectionAction.Reply,
            SelectionAction.Copy,
            SelectionAction.Star,
            SelectionAction.Delete,
            SelectionAction.SelectText
        ),
        QuickBar("m6", outgoing = false, current = null),
        connected = true
    )

    /** AC-1: the bar and the toolbar take the place of the top bar and the composer. */
    @Test
    fun selectingShowsItsBars() {
        val done = mutableListOf<Any>()
        rule.setContent {
            ZapTheme {
                SampleConversationScreen(
                    mayaState.copy(selection = selected),
                    selectionCallbacks = SelectionCallbacks(
                        onToggle = { done.add(it) },
                        onClose = { done += "close" },
                        onAction = { done += it },
                        onReact = { done += it }
                    )
                )
            }
        }
        rule.onNodeWithTag(COMPOSER_TAG).assertDoesNotExist()
        rule.onNodeWithTag(SELECTION_BAR_TAG).assertExists()
        for (label in listOf("Reply", "Copy", "Star", "Delete", "React with 😂", "End selection")) {
            rule.onNodeWithContentDescription(label).performClick()
        }
        rule.onNodeWithContentDescription("More options").performClick()
        rule.onNodeWithText("Select text").performClick()
        assertEquals(
            listOf(
                SelectionAction.Reply,
                SelectionAction.Copy,
                SelectionAction.Star,
                SelectionAction.Delete,
                "😂",
                "close",
                SelectionAction.SelectText
            ),
            done
        )
    }

    /** AC-2: nothing in a bubble opens while selecting: the whole row selects. */
    @Test
    fun aTapSelectsWhateverIsUnderIt() {
        val toggled = mutableListOf<String>()
        val opened = mutableListOf<String>()
        val conversation = SampleConversations.mayaConversation.copy(
            messages = SampleConversations.mayaMessagesWithCard
        )
        rule.setContent {
            ZapTheme {
                SampleConversationScreen(
                    mayaState.copy(
                        items = sampleItems(conversation, false),
                        selection = selected.copy(quickBar = null)
                    ),
                    bubbleActions = BubbleActions(
                        onOpenLink = { opened += it },
                        onMediaTap = { opened += it.id },
                        onQuoteTap = { opened += it.id },
                        onReactionsTap = { opened += it.id }
                    ),
                    selectionCallbacks = SelectionCallbacks(onToggle = { toggled.add(it) })
                )
            }
        }
        val card = rule.onNodeWithContentDescription("trails.example.org/eagle-ridge", substring = true)
        card.performTouchInput { click(Offset(centerX, top + 40f)) }
        card.performTouchInput { longClick(Offset(centerX, top + 40f)) }
        val photo = rule.onNodeWithContentDescription("The view from last time", substring = true)
        photo.performTouchInput { click() }
        rule.onNodeWithContentDescription("Yes, dry all weekend", substring = true).performTouchInput {
            click(centerRight - Offset(60f, 0f))
        }
        assertEquals(listOf("m2", "m2", "m4", "m3"), toggled)
        assertEquals(emptyList<String>(), opened)
        // TalkBack's double tap does the same.
        photo.performSemanticsAction(SemanticsActions.OnClick)
        assertEquals("m4", toggled.last())
        // And finds no button without a name over the messages (review of change 022).
        val named = SemanticsMatcher.keyIsDefined(SemanticsProperties.ContentDescription)
        val inList = hasAnyAncestor(hasTestTag(LIST_TAG))
        rule.onAllNodes(hasClickAction() and inList and named.not()).assertCountEquals(0)
    }

    /** A message on its way out takes no taps while selecting, and no reply (review of change 022). */
    @Test
    fun aMessageOnItsWayOutDoesNothing() {
        val done = mutableListOf<String>()
        val marks = Marks(removing = setOf("m4"))
        val going = sampleItems(SampleConversations.mayaConversation, false, marks = marks)
        assertFalse(going.filterIsInstance<ConvItem.Bubble>().first { it.message.id == "m4" }.replyable)
        rule.setContent {
            ZapTheme {
                SampleConversationScreen(
                    mayaState.copy(items = going, selection = selected.copy(quickBar = null)),
                    bubbleActions = BubbleActions(onMediaTap = { done += it.id }, onReply = { done += it.id }),
                    selectionCallbacks = SelectionCallbacks(onToggle = { done.add(it) })
                )
            }
        }
        val photo = rule.onNodeWithContentDescription("The view from last time", substring = true)
        photo.performTouchInput { click() }
        photo.performTouchInput { swipeRight() }
        rule.waitForIdle()
        assertEquals(emptyList<String>(), done)
    }

    /** A tap on the quote and on the reactions, and the same for TalkBack. */
    @Test
    fun quoteAndReactionTaps() {
        val done = mutableListOf<String>()
        rule.setContent {
            ZapTheme {
                SampleConversationScreen(
                    mayaState,
                    bubbleActions = BubbleActions(
                        onQuoteTap = { done += "quote ${it.id}" },
                        onReactionsTap = { done += "reactions ${it.id}" },
                        onSelect = { done += "select ${it.id}" },
                        onDelete = { done += "delete ${it.id}" }
                    )
                )
            }
        }
        val bubble = rule.onNodeWithContentDescription("Yes, dry all weekend", substring = true)
        val actions = bubble.fetchSemanticsNode().config[SemanticsActions.CustomActions]
        assertEquals(
            listOf("Reply", "React", "Forward", "Delete", "Go to the quoted message", "See reactions"),
            actions.map { it.label }
        )
        rule.runOnUiThread { actions.drop(1).forEach { it.action() } }
        assertEquals(listOf("select m3", "delete m3", "quote m3", "reactions m3"), done)
        bubble.performTouchInput { longClick() }
        assertEquals("select m3", done.last())
    }

    @Test
    fun theDeleteQuestion() {
        val done = mutableListOf<String>()
        var everyone by mutableStateOf(true)
        rule.setContent {
            ZapTheme {
                SampleConversationScreen(
                    mayaState.copy(selection = selected, panel = PanelUi.Delete(3, everyone)),
                    selectionCallbacks = SelectionCallbacks(
                        onDeleteForMe = { done += "me" },
                        onDeleteForEveryone = { done += "everyone" },
                        onClosePanel = { done += "cancel" }
                    )
                )
            }
        }
        rule.onNodeWithText("Delete 3 messages?").assertExists()
        listOf("Delete for everyone", "Delete for me", "Cancel").forEach { rule.onNodeWithText(it).performClick() }
        assertEquals(listOf("everyone", "me", "cancel"), done)
        everyone = false
        rule.waitForIdle()
        rule.onNodeWithText("Delete for everyone").assertDoesNotExist()
    }

    /** AC-12: a text that was not sent keeps its retry, and a delete dims it until WhatsApp confirms. */
    @Test
    fun notSentTextIsDeletedAndRetried() {
        val conversation = SampleConversations.mayaConversation.copy(
            messages = SampleConversations.mayaMessages + SampleConversations.ownSends
        )
        val done = mutableListOf<String>()
        rule.setContent {
            ZapTheme {
                SampleConversationScreen(
                    mayaState.copy(items = sampleItems(conversation, false)),
                    bubbleActions = BubbleActions(
                        onRetry = { done += "retry ${it.id}" },
                        onDelete = { done += "delete ${it.id}" }
                    )
                )
            }
        }
        val bubble = rule.onNodeWithContentDescription("And the map", substring = true)
        bubble.performSemanticsAction(SemanticsActions.OnClick)
        val delete =
            bubble.fetchSemanticsNode().config[SemanticsActions.CustomActions].single { it.label == "Delete" }
        rule.runOnUiThread { delete.action() }
        assertEquals(listOf("retry m9", "delete m9"), done)
    }
}
