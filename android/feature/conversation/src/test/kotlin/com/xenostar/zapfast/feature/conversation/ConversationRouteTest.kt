package com.xenostar.zapfast.feature.conversation

import android.content.Context
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.text.input.TextFieldValue
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.data.Jump
import com.xenostar.zapfast.core.data.JumpState
import com.xenostar.zapfast.core.data.ReplyRequests
import com.xenostar.zapfast.core.data.VisibleChat
import com.xenostar.zapfast.core.data.media.Handover
import com.xenostar.zapfast.core.data.upload.MediaSent
import com.xenostar.zapfast.core.data.upload.SentMedia
import com.xenostar.zapfast.core.designsystem.theme.SchemeSource
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme
import com.xenostar.zapfast.core.model.ChatMessage
import com.xenostar.zapfast.core.model.CoreState
import com.xenostar.zapfast.core.model.DraftItem
import com.xenostar.zapfast.core.model.LinkStatus
import com.xenostar.zapfast.core.model.MessageContent
import com.xenostar.zapfast.core.model.MessageRef
import com.xenostar.zapfast.core.model.PendingUpload
import com.xenostar.zapfast.core.model.Pin
import com.xenostar.zapfast.core.model.Reaction
import com.xenostar.zapfast.core.model.Receipt
import com.xenostar.zapfast.core.model.Refusal
import com.xenostar.zapfast.core.model.SendDraft
import com.xenostar.zapfast.core.model.SendItem
import com.xenostar.zapfast.core.model.SendOrigin
import com.xenostar.zapfast.core.model.SendRefusal
import com.xenostar.zapfast.core.model.UploadId
import com.xenostar.zapfast.core.model.UploadKind
import com.xenostar.zapfast.core.model.UploadMedia
import com.xenostar.zapfast.core.model.UploadState
import com.xenostar.zapfast.core.samples.SampleChats
import com.xenostar.zapfast.core.samples.SampleConversations
import com.xenostar.zapfast.core.testing.FakeChatRepository
import com.xenostar.zapfast.core.testing.FakeComposerRepository
import com.xenostar.zapfast.core.testing.FakeConversationRepository
import com.xenostar.zapfast.core.testing.FakeForwardRepository
import com.xenostar.zapfast.core.testing.FakeLinkRepository
import com.xenostar.zapfast.core.testing.FakeMediaRepository
import com.xenostar.zapfast.core.testing.FakeMessageActionsRepository
import com.xenostar.zapfast.core.testing.FakePinRepository
import com.xenostar.zapfast.core.testing.FakeSendDrafts
import com.xenostar.zapfast.core.testing.FakeTextClipboard
import com.xenostar.zapfast.core.testing.FakeUploadRepository
import com.xenostar.zapfast.core.testing.RecordingHaptics
import com.xenostar.zapfast.core.testing.setAnimatorScale
import com.xenostar.zapfast.feature.conversation.voice.voiceParts
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.update
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

/** From the row's side into a short bubble, in pixels. */
private const val BUBBLE_X = 60f

/** AC-2, AC-7 and AC-14 (spec 025) with the real view model and the activity's own lifecycle. */
@RunWith(AndroidJUnit4::class)
class ConversationRouteTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val maya = SampleConversations.maya.copy(unread = 0)
    private val conversations = FakeConversationRepository()
    private val composer = FakeComposerRepository()
    private val actions = FakeMessageActionsRepository()
    private val pins = FakePinRepository()
    private val uploads = FakeUploadRepository()
    private val drafts = FakeSendDrafts()
    private val mediaSent = MediaSent()
    private var previews = 0
    private val link = FakeLinkRepository().apply { state.value = CoreState.Running(LinkStatus.Connected) }
    private val sample = SampleConversations.mayaMessages.first()
    private val viewModel by lazy {
        ConversationViewModel(
            maya.id.value,
            conversations,
            FakeChatRepository().apply { chats.value = listOf(maya) },
            link,
            VisibleChat(),
            { SampleChats.ZONE },
            ApplicationProvider.getApplicationContext<Context>(),
            Dispatchers.Main.immediate,
            composer,
            clock,
            FakeMediaRepository(),
            actions,
            FakeTextClipboard(),
            ReplyRequests(),
            FakeForwardRepository(),
            pins,
            uploads,
            attaching(drafts, sent = mediaSent), keeping(),
            voiceParts()
        ) { _, _, _ -> Handover.Opened }
    }

    private var rises = Rises()
    private val haptics = RecordingHaptics()
    private val clock = MovableClock()

    /** Another screen (the viewer) covers the chat, whose place in the shell's stack stays. */
    private var covered by mutableStateOf(false)

    /** A new composition, as after turning the phone. */
    private var turned by mutableIntStateOf(0)

    private fun message(n: Int, mine: Boolean = false) = sample.copy(
        id = "n$n",
        timeMs = sample.timeMs + n * 1_000L,
        content = MessageContent.Text("msg-$n."),
        fromMe = mine,
        receipt = if (mine) Receipt.Sent else Receipt.None,
        reactions = emptyList()
    )

    private fun show(messages: List<ChatMessage> = List(30) { message(it) }) {
        window(messages)
        rule.setContent {
            ZapTheme(source = SchemeSource.Preview) {
                CompositionLocalProvider(LocalHapticFeedback provides haptics) {
                    key(turned) {
                        if (!covered) {
                            rises = Rises()
                            ConversationRoute(viewModel, maya.id.value, onTop = true, onBack = {
                            }, onSend = { previews++ }, rises = rises)
                        }
                    }
                }
            }
        }
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
    }

    private fun window(messages: List<ChatMessage>) {
        val window = conversations.window(maya.id)
        window.value = SampleConversations.mayaConversation.copy(messages = messages)
    }

    private fun arrive(message: ChatMessage) = window(conversations.window(maya.id).value.messages + message)

    private fun idle(time: Duration = Duration.ZERO) = shadowOf(Looper.getMainLooper()).idleFor(time)

    private fun rose(frames: Int = 12): Boolean = (0 until frames).map {
        idle()
        Snapshot.sendApplyNotifications()
        rule.mainClock.advanceTimeByFrame()
        rises.running.isNotEmpty()
    }.any { it }

    private fun settle() = repeat(150) {
        idle()
        rule.mainClock.advanceTimeByFrame()
    }

    private fun awayAndBack(time: Duration) {
        rule.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        idle(time)
        arrive(message(30))
        idle(Duration.ofMillis(100))
        rule.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
    }

    private fun pinned(vararg ids: String) {
        pins.pins.value = mapOf(
            maya.id to ids.map { Pin(it, 1L, Long.MAX_VALUE, "pinned $it", emptyList(), byMe = true, by = null) }
        )
    }

    /** AC-21 (spec 022): a tap goes to the shown message, then the banner shows the next. */
    @Test
    fun theBannerGoesToEachPin() {
        pinned("n2", "n1")
        show()
        rule.mainClock.autoAdvance = true
        rule.onNodeWithContentDescription("Pinned message 1 of 2: pinned n2").performClick()
        rule.onNodeWithContentDescription("Pinned message 2 of 2: pinned n1").performClick()
        rule.onNodeWithContentDescription("Pinned message 1 of 2: pinned n2").assertIsDisplayed()
        rule.runOnIdle { assertEquals(listOf("n2", "n1"), conversations.jumps.map { it.id }) }
    }

    @Test
    fun thePinsList() {
        pinned("n2", "n1")
        show()
        rule.mainClock.autoAdvance = true
        rule.onNodeWithContentDescription("Show all pinned messages").performClick()
        rule.onNodeWithText("Pinned messages").assertExists()
        rule.onNodeWithText("pinned n1").performClick()
        rule.onNodeWithText("Pinned messages").assertDoesNotExist()
        rule.runOnIdle { assertEquals(listOf("n1"), conversations.jumps.map { it.id }) }
    }

    private fun upload(id: String, state: UploadState, atMs: Long = sample.timeMs + 100_000L) = PendingUpload(
        UploadId(id),
        maya.id,
        UploadKind.Photo,
        UploadMedia("image/jpeg", 5L, null, 4, 3, null, null),
        caption = "caption $id",
        replies = false,
        viewOnce = false,
        hd = false,
        state = state,
        sentAtMs = atMs
    )

    /** Review of the plan (change 028): the owner reads older messages while a photo goes out. */
    @Test
    fun aFinishedUploadDoesNotMoveTheList() {
        val sending = upload("a", UploadState.Uploading(90))
        uploads.uploads.value = listOf(sending)
        show()
        rule.mainClock.autoAdvance = true
        rule.onNodeWithTag(LIST_TAG).performScrollToIndex(20)
        rule.waitForIdle()
        fun place() = rule.onNodeWithText("msg-10.", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val before = place()
        fun assertStill(what: String) {
            rule.waitForIdle()
            assertEquals(what, before, place())
        }
        uploads.uploads.value = listOf(sending.copy(state = UploadState.Sending("n30")))
        window(List(31) { message(it, mine = it == 30) })
        assertStill("it became its message")
        uploads.uploads.value = emptyList()
        assertStill("it is sent")
        uploads.uploads.value = listOf(upload("b", UploadState.Waiting))
        assertStill("another waits")
        uploads.uploads.value = emptyList()
        assertStill("and is cancelled")
    }

    /** AC-14 (spec 028). */
    @Test
    fun comingBackShowsTheUploadWhereItIs() {
        uploads.uploads.value = listOf(upload("a", UploadState.Uploading(10)))
        show()
        rule.mainClock.autoAdvance = true
        rule.onNodeWithContentDescription("10 percent", substring = true).assertExists()
        covered = true
        rule.waitForIdle()
        uploads.uploads.value = listOf(upload("a", UploadState.Uploading(60)))
        covered = false
        rule.waitForIdle()
        rule.onNodeWithContentDescription("60 percent", substring = true).assertExists()
    }

    private fun covering(block: () -> Unit) {
        covered = true
        rule.waitForIdle()
        block()
        covered = false
        rule.waitForIdle()
    }

    /** AC-9 (spec 028): the send preview is over the chat meanwhile. */
    @Test
    fun sendingMediaClearsWhatBecameACaption() {
        show()
        rule.mainClock.autoAdvance = true
        rule.runOnIdle {
            viewModel.onReply(message(3))
            viewModel.onValueChange(TextFieldValue("Look"))
        }
        covering { mediaSent.tell(maya.id, SentMedia("Look", "n3")) }
        assertEquals("", viewModel.composerUi.value.value.text)
        assertEquals(ComposerUi.Mode.Normal, viewModel.composerUi.value.mode)
        assertEquals("", composer.drafts.value[maya.id].orEmpty())
    }

    /** Another text by now, or one whose photo was taken out. */
    @Test
    fun aRefusedTextStays() {
        show()
        rule.mainClock.autoAdvance = true
        rule.runOnIdle { viewModel.onValueChange(TextFieldValue("Look\nand this")) }
        covering { mediaSent.tell(maya.id, SentMedia("Look", null)) }
        covering { mediaSent.tell(maya.id, SentMedia(null, null)) }
        assertEquals("Look\nand this", viewModel.composerUi.value.value.text)
    }

    @Test
    fun sendingMediaGoesToTheBottom() {
        show()
        rule.mainClock.autoAdvance = true
        rule.onNodeWithTag(LIST_TAG).performScrollToIndex(20)
        rule.waitForIdle()
        covering {
            uploads.uploads.value = listOf(upload("a", UploadState.Waiting), upload("b", UploadState.Waiting))
            mediaSent.tell(maya.id, SentMedia(null, null, UploadId("b")))
        }
        rule.onNodeWithContentDescription("caption b", substring = true).assertIsDisplayed()
    }

    /** With a draft the send preview is asked for, each time the chat is shown. */
    @Test
    fun aDraftOpensThePreview() {
        show()
        rule.mainClock.autoAdvance = true
        assertEquals(0, previews)
        val item = SendItem("content://a", "image/jpeg", 5L, null, SendOrigin.Gallery)
        drafts.drafts.value = mapOf(maya.id to SendDraft(listOf(DraftItem("a", item)), "a", SendOrigin.Gallery))
        rule.waitForIdle()
        assertEquals(1, previews)
        covering { }
        assertEquals(2, previews)
        drafts.drafts.value = emptyMap()
        covering { }
        assertEquals("sent or discarded", 2, previews)
    }

    /** AC-9: also when the window ends before the newest message, after a jump. */
    @Test
    fun sendingMediaReopensTheNewest() {
        show()
        rule.mainClock.autoAdvance = true
        conversations.window(maya.id).update { it.copy(newestTrimmed = true) }
        covering { mediaSent.tell(maya.id, SentMedia(null, null, UploadId("b"))) }
        assertEquals(1, conversations.count("reopenNewest"))
    }

    /** It went so fast that it is a message by the time the chat is back. */
    @Test
    fun anUploadThatIsAMessageAlreadyIsGoneToAsWell() {
        show()
        rule.mainClock.autoAdvance = true
        rule.onNodeWithTag(LIST_TAG).performScrollToIndex(20)
        rule.waitForIdle()
        covering {
            uploads.uploads.value = listOf(upload("a", UploadState.Sending("n30")))
            window(List(31) { message(it, mine = it == 30) })
            mediaSent.tell(maya.id, SentMedia(null, null, UploadId("a")))
        }
        rule.onNodeWithText("msg-30.", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun whatArrivesOnScreenRises() {
        show()
        arrive(message(30))
        assertTrue(rose())
    }

    /** The state is still collected for five seconds after the screen goes. */
    @Test
    fun whatArrivedDuringAShortAbsenceDoesNotRise() {
        show()
        awayAndBack(Duration.ofSeconds(1))
        assertFalse(rose())
        settle()
        arrive(message(31))
        assertTrue(rose())
    }

    @Test
    fun whatArrivedDuringALongAbsenceDoesNotRise() {
        show()
        awayAndBack(Duration.ofSeconds(8))
        assertFalse(rose())
        settle()
        arrive(message(31))
        assertTrue(rose())
    }

    @Test
    fun backFromTheViewerDoesNotRise() {
        show()
        covered = true
        settle()
        arrive(message(30))
        settle()
        covered = false
        assertFalse(rose())
        settle()
        arrive(message(31))
        assertTrue(rose())
    }

    @Test
    fun turningThePhoneDoesNotRise() {
        show()
        turned++
        arrive(message(30))
        assertFalse(rose())
    }

    /** Leaving while a message is on its way: on return it is in its place. */
    @Test
    fun leavingDuringARiseLeavesNothingHalfDrawn() {
        show()
        arrive(message(30))
        assertTrue(rose(5))
        rule.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        idle(Duration.ofSeconds(1))
        rule.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        rose(1)
        assertTrue(rises.running.isEmpty())
    }

    private fun send() {
        viewModel.onValueChange(TextFieldValue("Hi"))
        viewModel.onSend()
    }

    /** At the newest message a send does not scroll, so its message rises. */
    @Test
    fun anOwnMessageSentAtTheNewestRises() {
        show()
        send()
        assertFalse(rose(3))
        arrive(message(30, mine = true))
        assertTrue(rose())
    }

    /** From further up the list goes to the newest message, and nothing rises, whenever the message comes. */
    private fun sentFromAbove(framesBeforeItComes: Int) {
        show()
        rule.mainClock.autoAdvance = true
        rule.onNodeWithTag(LIST_TAG).performScrollToIndex(6)
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
        send()
        rose(framesBeforeItComes)
        arrive(message(30, mine = true))
        assertFalse(rose(60))
        settle()
        assertAtTheBox(30)
    }

    /** The list ends at message [n]: its bottom is at the message box. */
    private fun assertAtTheBox(n: Int) {
        val list = rule.onNodeWithTag(LIST_TAG).fetchSemanticsNode()
        val node = rule.onNode(hasContentDescription("msg-$n.", substring = true)).fetchSemanticsNode()
        val gap = list.positionInRoot.y + list.size.height - (node.positionInRoot.y + node.size.height)
        assertTrue("$gap px above the box", gap in 0f..40f)
    }

    /** A few pixels from the newest is still "at the newest message": the next one, once there, rises. */
    @Test
    fun anOwnMessageSentCloseToTheNewestIsNotFromAbove() {
        show()
        rule.onNodeWithTag(LIST_TAG).performTouchInput { swipe(center, center + Offset(0f, 60f), 400) }
        settle()
        send()
        rose(90)
        arrive(message(30, mine = true))
        assertTrue(rose())
        settle()
        assertAtTheBox(30)
    }

    /** The message ends the first scroll on its way; the second send must scroll all the same. */
    @Test
    fun aScrollCutShortDoesNotEndTheNext() {
        sentFromAbove(5)
        rule.mainClock.autoAdvance = true
        rule.onNodeWithTag(LIST_TAG).performScrollToIndex(6)
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
        send()
        settle()
        assertAtTheBox(30)
    }

    @Test
    fun sentFromAboveArrivingAtOnce() = sentFromAbove(0)

    @Test
    fun sentFromAboveArrivingDuringTheScroll() = sentFromAbove(5)

    @Test
    fun sentFromAboveArrivingAfterTheScroll() = sentFromAbove(90)

    private fun rejects(): Int {
        rose(4)
        return haptics.played.count { it == HapticFeedbackType.Reject }
    }

    private fun fail(id: String) = window(
        conversations.window(maya.id).value.messages.map { if (it.id == id) it.copy(receipt = Receipt.Failed) else it }
    )

    /** AC-7: only while the chat is on screen, also after a refusal WhatsApp sends later. */
    @Test
    fun aFailureOnScreenIsFelt() {
        show()
        arrive(message(30, mine = true))
        assertEquals(0, rejects())
        fail("n30")
        assertEquals(1, rejects())
        covered = true
        rose(4)
        arrive(message(31, mine = true))
        fail("n31")
        composer.refusals.tryEmit(SendRefusal(maya.id, "Hi", null, Refusal.Other))
        assertEquals(1, rejects())
        covered = false
        assertEquals(1, rejects())
    }

    /** The button's own "rejected" counts: a refusal that follows at once is not felt again. */
    @Test
    fun aRefusalAtTheTapIsFeltOnce() {
        show()
        rule.mainClock.autoAdvance = true
        viewModel.onValueChange(TextFieldValue("Hi"))
        composer.running = false
        rule.onNodeWithContentDescription("Send").performClick()
        composer.refusals.tryEmit(SendRefusal(maya.id, "Hi", null, Refusal.Other))
        rule.waitForIdle()
        assertEquals(listOf(HapticFeedbackType.Reject), haptics.played)
    }

    @Test
    fun turningThePhoneAfterAFailureIsSilent() {
        show()
        arrive(message(30, mine = true))
        rose(4)
        fail("n30")
        assertEquals(1, rejects())
        turned++
        assertEquals(1, rejects())
    }

    @Test
    fun withReducedMotionAFailureIsStillFelt() {
        setAnimatorScale(0f)
        try {
            show()
            arrive(message(30, mine = true))
            rose(4)
            fail("n30")
            assertEquals(1, rejects())
        } finally {
            setAnimatorScale(1f)
        }
    }

    /** The 15 minutes pass while the message is selected. */
    @Test
    fun editChosenTooLateIsFelt() {
        clock.now = Instant.ofEpochMilli(sample.timeMs + 60_000L)
        show(listOf(message(0), message(1, mine = true)))
        rule.mainClock.autoAdvance = true
        rule.onNode(
            hasContentDescription("msg-1.", substring = true)
        ).performSemanticsAction(SemanticsActions.OnLongClick)
        rule.waitForIdle()
        clock.now = clock.now.plus(Duration.ofMinutes(16))
        rule.onNodeWithContentDescription("Edit").performClick()
        rule.waitForIdle()
        assertEquals(listOf(HapticFeedbackType.Reject), haptics.played.filter { it == HapticFeedbackType.Reject })
    }

    /** A clock the test moves. */
    private class MovableClock : Clock() {
        var now: Instant = Instant.now()

        override fun getZone(): ZoneId = ZoneOffset.UTC

        override fun withZone(zone: ZoneId?): Clock = this

        override fun instant(): Instant = now
    }

    private fun bubble(n: Int) = rule.onNode(hasContentDescription("msg-$n.", substring = true))

    private fun select(n: Int) {
        rule.mainClock.autoAdvance = true
        bubble(n).performSemanticsAction(SemanticsActions.OnLongClick)
        rule.waitForIdle()
    }

    /** AC-1: a finger held on a message selects it, and lifting it changes nothing. */
    @Test
    fun aHeldFingerSelects() {
        show()
        rule.mainClock.autoAdvance = true
        // The bubble is at the start of its row; the row is what a test finds.
        bubble(29).performTouchInput { longClick(centerLeft + Offset(BUBBLE_X, 0f)) }
        rule.waitForIdle()
        rule.onNodeWithTag(SELECTION_BAR_TAG).assertExists()
        assertEquals(setOf("n29"), viewModel.state.value.selection!!.ids)
        rule.onNodeWithContentDescription("Star").assertExists()
    }

    /** AC-24: a selection and what is open over the chat outlive a turn of the phone. */
    @Test
    fun turningThePhoneKeepsTheSelection() {
        show()
        select(29)
        rule.onNodeWithTag(SELECTION_BAR_TAG).assertExists()
        turned++
        rule.waitForIdle()
        rule.onNodeWithTag(SELECTION_BAR_TAG).assertExists()
        assertEquals(setOf("n29"), viewModel.state.value.selection!!.ids)
    }

    /** AC-24: so does the sheet of who reacted. */
    @Test
    fun turningThePhoneKeepsTheReactionsSheet() {
        val liked = message(29).copy(reactions = listOf(Reaction("maya", fromMe = false, emoji = "👍")))
        show(List(29) { message(it) } + liked)
        rule.mainClock.autoAdvance = true
        rule.runOnIdle { viewModel.onReactionsTap(liked) }
        rule.onNodeWithText("Reactions").assertExists()
        turned++
        rule.waitForIdle()
        rule.onNodeWithText("Reactions").assertExists()
    }

    /** AC-2: Back ends the selection and stays in the chat. */
    @Test
    fun backEndsTheSelection() {
        show()
        select(29)
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        rule.waitForIdle()
        rule.onNodeWithTag(SELECTION_BAR_TAG).assertDoesNotExist()
        rule.onNodeWithTag(COMPOSER_TAG).assertExists()
    }

    /** The composer is away while selecting; the keyboard still comes up for the reply. */
    @Test
    fun replyFromASelectionTakesTheFocus() {
        show()
        select(29)
        rule.onNodeWithContentDescription("Reply").performClick()
        rule.waitForIdle()
        rule.onNode(hasSetTextAction()).assertIsFocused()
        assertTrue(viewModel.composerUi.value.mode is ComposerUi.Mode.Reply)
        assertFalse(viewModel.composerUi.value.wantsFocus)
    }

    /** AC-13: a message far back comes to the middle, and the newest are one tap away. */
    @Test
    fun quoteTapFarBack() {
        show()
        rule.mainClock.autoAdvance = true
        val old = List(60) { message(it - 1_000) }
        conversations.window(maya.id).value = SampleConversations.mayaConversation.copy(
            messages = old,
            newestTrimmed = true,
            jump = Jump(MessageRef(maya.id, "n-980"), JumpState.Ready)
        )
        rule.waitForIdle()
        val list = rule.onNodeWithTag(LIST_TAG).fetchSemanticsNode().boundsInRoot
        val target = bubble(-980).fetchSemanticsNode().boundsInRoot
        assertEquals(list.center.y, target.center.y, list.height / 10)
        assertEquals(1, conversations.count("clearJump"))
        rule.onNodeWithTag(JUMP_TAG).performClick()
        assertEquals(1, conversations.count("reopenNewest"))
    }

    /** Review of change 022: a finger on the list ends the scroll to a quote, and the jump with it. */
    @Test
    fun aFingerOnTheWayToAQuoteEndsTheJump() {
        show()
        val window = conversations.window(maya.id)
        window.value = window.value.copy(jump = Jump(MessageRef(maya.id, "n15"), JumpState.Ready))
        repeat(6) {
            idle()
            rule.mainClock.advanceTimeByFrame()
        }
        assertEquals("still on its way", 0, conversations.count("clearJump"))
        rule.onNodeWithTag(LIST_TAG).performTouchInput {
            down(center)
            moveBy(Offset(0f, 40f))
            up()
        }
        settle()
        assertEquals(1, conversations.count("clearJump"))
    }

    /** Review of change 022: back at the newest messages after a far jump, what came meanwhile is read. */
    @Test
    fun theNewestAfterAFarJumpAreRead() {
        show()
        rule.mainClock.autoAdvance = true
        val window = conversations.window(maya.id)
        window.value = window.value.copy(latestIncomingId = "n29")
        rule.waitForIdle()
        rule.onNodeWithTag(LIST_TAG).performScrollToIndex(28)
        rule.waitForIdle()
        window.value = window.value.copy(messages = List(5) { message(it - 1_000) }, newestTrimmed = true)
        rule.waitForIdle()
        window.value = window.value.copy(latestIncomingId = "n30")
        rule.waitForIdle()
        assertEquals("one came while away", 1, viewModel.state.value.jumpCount)
        window.value = window.value.copy(messages = List(31) { message(it) }, newestTrimmed = false)
        rule.waitForIdle()
        assertEquals(0, viewModel.state.value.jumpCount)
    }

    /** At the end of a window without the newest messages, the jump button stays: nothing else leads to them. */
    @Test
    fun theEndOfATrimmedWindowIsNotTheNewest() {
        show()
        rule.mainClock.autoAdvance = true
        conversations.window(maya.id).value = SampleConversations.mayaConversation.copy(
            messages = List(5) { message(it - 1_000) },
            newestTrimmed = true
        )
        rule.waitForIdle()
        rule.onNodeWithTag(JUMP_TAG).assertExists()
    }
}
