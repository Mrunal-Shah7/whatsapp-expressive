package com.xenostar.zapfast.feature.conversation

import android.content.Context
import androidx.compose.ui.text.input.TextFieldValue
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.data.ActionFailure
import com.xenostar.zapfast.core.data.ActionOutcome
import com.xenostar.zapfast.core.data.ConversationStore
import com.xenostar.zapfast.core.data.CopyResult
import com.xenostar.zapfast.core.data.ForwardOutcome
import com.xenostar.zapfast.core.data.Jump
import com.xenostar.zapfast.core.data.JumpState
import com.xenostar.zapfast.core.data.PinFailure
import com.xenostar.zapfast.core.data.REVOKE_WINDOW_MS
import com.xenostar.zapfast.core.data.ReplyRequests
import com.xenostar.zapfast.core.data.VisibleChat
import com.xenostar.zapfast.core.data.media.Handover
import com.xenostar.zapfast.core.data.media.SaveResult
import com.xenostar.zapfast.core.model.Attachment
import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.ChatMessage
import com.xenostar.zapfast.core.model.CoreState
import com.xenostar.zapfast.core.model.ForwardRequest
import com.xenostar.zapfast.core.model.LinkStatus
import com.xenostar.zapfast.core.model.MediaKind
import com.xenostar.zapfast.core.model.MentionRef
import com.xenostar.zapfast.core.model.MessageContent
import com.xenostar.zapfast.core.model.MessageRef
import com.xenostar.zapfast.core.model.Pin
import com.xenostar.zapfast.core.model.PinFor
import com.xenostar.zapfast.core.model.Reaction
import com.xenostar.zapfast.core.model.Receipt
import com.xenostar.zapfast.core.samples.SampleChats
import com.xenostar.zapfast.core.samples.SampleConversations
import com.xenostar.zapfast.core.testing.FakeChatRepository
import com.xenostar.zapfast.core.testing.FakeComposerRepository
import com.xenostar.zapfast.core.testing.FakeConversationRepository
import com.xenostar.zapfast.core.testing.FakeForwardRepository
import com.xenostar.zapfast.core.testing.FakeLinkRepository
import com.xenostar.zapfast.core.testing.FakeMediaRepository
import com.xenostar.zapfast.core.testing.FakeMessageActionsRepository
import com.xenostar.zapfast.core.testing.FakeMessageActionsRepository.Call
import com.xenostar.zapfast.core.testing.FakePinRepository
import com.xenostar.zapfast.core.testing.FakeTextClipboard
import com.xenostar.zapfast.core.testing.FakeUploadRepository
import com.xenostar.zapfast.core.testing.MainDispatcherRule
import com.xenostar.zapfast.feature.conversation.ComposerUi.Mode
import com.xenostar.zapfast.feature.conversation.voice.voiceParts
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Spec 022, part 1: what the owner does with a selection, on fakes (AC-2, AC-4, AC-7, AC-9 to AC-16). */
@RunWith(AndroidJUnit4::class)
class MessageActionsViewModelTest {
    @get:Rule
    val main = MainDispatcherRule()

    private val conversations = FakeConversationRepository()
    private val maya = SampleConversations.maya.copy(unread = 0)
    private val chats = FakeChatRepository().apply { this.chats.value = listOf(maya) }
    private val link = FakeLinkRepository()
    private val composer = FakeComposerRepository()
    private val actions = FakeMessageActionsRepository()
    private val clipboard = FakeTextClipboard()
    private val replies = ReplyRequests()
    private val forwards = FakeForwardRepository()
    private val pins = FakePinRepository()
    private var clock: Clock = Clock.systemUTC()
    private var keeper = keeping()

    private fun viewModel() = ConversationViewModel(
        maya.id.value,
        conversations,
        chats,
        link,
        VisibleChat(),
        { SampleChats.ZONE },
        ApplicationProvider.getApplicationContext<Context>(),
        main.dispatcher,
        composer,
        clock,
        FakeMediaRepository(),
        actions,
        clipboard,
        replies,
        forwards,
        pins,
        FakeUploadRepository(),
        attaching(),
        keeper,
        voiceParts()
    ) { _, _, _ -> Handover.Opened }

    private fun test(block: suspend TestScope.(ConversationViewModel) -> Unit) = runTest(main.dispatcher) {
        val vm = viewModel()
        backgroundScope.launch { vm.state.collect {} }
        runCurrent()
        block(vm)
    }

    private fun window() = conversations.window(maya.id)

    private fun connect() {
        link.state.value = CoreState.Running(LinkStatus.Connected)
    }

    private val effects = mutableListOf<SelectionEffect>()

    /** The chat on screen, with [messages], as the owner sees it before a selection. */
    private fun selecting(
        messages: List<ChatMessage> = SampleConversations.mayaMessages,
        block: suspend TestScope.(ConversationViewModel) -> Unit
    ) {
        val sent = messages.maxOf { it.timeMs }
        clock = Clock.fixed(Instant.ofEpochMilli(sent + 60_000L), ZoneOffset.UTC)
        test { vm ->
            effects.clear()
            backgroundScope.launch { vm.effects.collect { effects += it } }
            conversations.ownIds.value = setOf(SampleConversations.OWN_ID)
            connect()
            vm.onScreen(true)
            window().value = SampleConversations.mayaConversation.copy(messages = messages)
            runCurrent()
            block(vm)
        }
    }

    private fun TestScope.pick(vm: ConversationViewModel, vararg ids: String) {
        ids.forEach {
            vm.onToggle(it)
            runCurrent()
        }
    }

    private fun failed() = effects.filterIsInstance<SelectionEffect.Failed>().map { it.words }

    @Test
    fun selectAndTakeOut() = selecting { vm ->
        assertNull(vm.state.value.selection)
        pick(vm, "m1", "m3")
        assertEquals(setOf("m1", "m3"), vm.state.value.selection!!.ids)
        pick(vm, "m1", "m3")
        assertNull("the last one out ends it", vm.state.value.selection)
    }

    @Test
    fun reactAndTakeBack() = selecting { vm ->
        pick(vm, "m1")
        vm.onReact("👍")
        runCurrent()
        assertNull("done", vm.state.value.selection)
        val mine = SampleConversations.mayaMessages.map {
            if (it.id == "m1") it.copy(reactions = listOf(Reaction("me", true, "❤"))) else it
        }
        window().value = SampleConversations.mayaConversation.copy(messages = mine)
        pick(vm, "m1")
        vm.onReact("❤️")
        assertEquals(
            listOf(Call.React(MessageRef(maya.id, "m1"), "👍"), Call.React(MessageRef(maya.id, "m1"), null)),
            actions.calls
        )
    }

    @Test
    fun starAndItsMark() = selecting { vm ->
        actions.stars.value = mapOf(maya.id to setOf("m1"))
        pick(vm, "m1", "m2")
        vm.onAction(SelectionAction.Star)
        assertEquals(listOf<Call>(Call.Star(maya.id, listOf("m1", "m2"), true)), actions.calls)
        val starred = vm.state.value.items.filterIsInstance<ConvItem.Bubble>().filter { it.starred }
        assertEquals(listOf("m1"), starred.map { it.message.id })
    }

    @Test
    fun copyNotices() = selecting { vm ->
        conversations.ownName.value = "Sam"
        pick(vm, "m1")
        vm.onAction(SelectionAction.Copy)
        pick(vm, "m3", "m1")
        clipboard.result = CopyResult.Copied
        vm.onAction(SelectionAction.Copy)
        runCurrent()
        assertEquals("Hey! Did you see the trail conditions update?", clipboard.copied[0])
        val lines = clipboard.copied[1].lines()
        assertTrue("the chat's order: ${lines[0]}", "Hey! Did you see" in lines[0])
        assertTrue(lines[1], "] Sam: (replying to " in lines[1])
        assertEquals(
            listOf(SelectionEffect.Copied, SelectionEffect.Copied, SelectionEffect.CopiedNotice(2)),
            effects
        )
        assertNull(vm.state.value.selection)
        clipboard.result = CopyResult.TooLong
        pick(vm, "m1", "m2")
        vm.onAction(SelectionAction.Copy)
        runCurrent()
        assertEquals(listOf(R.string.conv_copy_too_long), failed())
        assertEquals("fewer can be tried", 2, vm.state.value.selection!!.ids.size)
    }

    @Test
    fun deleteChoices() = selecting { vm ->
        fun TestScope.question(vararg ids: String): PanelUi? {
            vm.onEndSelection()
            pick(vm, *ids)
            vm.onAction(SelectionAction.Delete)
            runCurrent()
            return vm.state.value.panel
        }
        assertEquals("an own one", PanelUi.Delete(1, everyone = true), question("m3"))
        assertEquals("a received one", PanelUi.Delete(1, everyone = false), question("m1"))
        assertEquals("both", PanelUi.Delete(2, everyone = false), question("m1", "m3"))
        vm.onDeleteForMe()
        runCurrent()
        assertEquals(listOf<Call>(Call.DeleteForMe(maya.id, listOf("m1", "m3"))), actions.calls)
        assertNull(vm.state.value.panel)
    }

    /** Two days pass while the question stands there: nothing is sent. */
    @Test
    fun tooLateAtTheTap() {
        val time = SampleConversations.mayaMessages.first { it.id == "m3" }.timeMs
        val moving = MovingClock(time + REVOKE_WINDOW_MS - 1)
        selecting { vm ->
            pick(vm, "m3")
            vm.onAction(SelectionAction.Delete)
            runCurrent()
            assertEquals(PanelUi.Delete(1, everyone = true), vm.state.value.panel)
        }
        clock = moving
        test { vm ->
            backgroundScope.launch { vm.effects.collect { effects += it } }
            connect()
            window().value = SampleConversations.mayaConversation
            runCurrent()
            pick(vm, "m3")
            vm.onAction(SelectionAction.Delete)
            runCurrent()
            assertEquals(PanelUi.Delete(1, everyone = true), vm.state.value.panel)
            moving.ms++
            vm.onDeleteForEveryone()
            runCurrent()
            assertEquals(listOf(R.string.conv_delete_everyone_late), failed())
            assertTrue(actions.calls.isEmpty())
        }
    }

    private class MovingClock(var ms: Long) : Clock() {
        override fun getZone(): ZoneId = ZoneOffset.UTC

        override fun withZone(zone: ZoneId?): Clock = this

        override fun instant(): Instant = Instant.ofEpochMilli(ms)
    }

    @Test
    fun offlineActions() = selecting { vm ->
        link.state.value = CoreState.Running(LinkStatus.Connecting)
        runCurrent()
        pick(vm, "m3")
        assertEquals(false, vm.state.value.selection!!.connected)
        vm.onReact("👍")
        vm.onAction(SelectionAction.Star)
        vm.onAction(SelectionAction.Delete)
        vm.onDeleteForMe()
        vm.onDeleteForEveryone()
        runCurrent()
        assertEquals(List(5) { R.string.conv_away }, failed())
        assertTrue(actions.calls.isEmpty())
        assertNull(vm.state.value.panel)
        vm.onAction(SelectionAction.SelectText)
        runCurrent()
        assertTrue(vm.state.value.panel is PanelUi.SelectText)
        vm.onAction(SelectionAction.Copy)
        assertEquals(1, clipboard.copied.size)
    }

    /** Review of change 022: the notice would be behind the question or the sheet. */
    @Test
    fun goingOfflineClosesWhatNeedsTheConnection() = selecting { vm ->
        pick(vm, "m3")
        vm.onAction(SelectionAction.Delete)
        runCurrent()
        assertTrue(vm.state.value.panel is PanelUi.Delete)
        link.state.value = CoreState.Running(LinkStatus.Connecting)
        runCurrent()
        vm.onDeleteForMe()
        runCurrent()
        assertNull(vm.state.value.panel)
        assertEquals("the selection stays", setOf("m3"), vm.state.value.selection!!.ids)
        assertEquals(listOf(R.string.conv_away), failed())
    }

    @Test
    fun selectedMessageDeletedElsewhere() = selecting { vm ->
        pick(vm, "m1", "m2")
        val messages = SampleConversations.mayaMessages
        window().value = SampleConversations.mayaConversation.copy(
            messages = messages.map { if (it.id == "m1") it.copy(content = MessageContent.Deleted) else it }
        )
        runCurrent()
        assertEquals(setOf("m2"), vm.state.value.selection!!.ids)
        window().value = SampleConversations.mayaConversation.copy(messages = messages.filter { it.id != "m2" })
        actions.removing.value = setOf(MessageRef(maya.id, "m1"))
        runCurrent()
        assertNull("neither a gone one nor one on its way out", vm.state.value.selection)
        actions.removing.value = emptySet()
        window().value = SampleConversations.mayaConversation.copy(messages = messages.filter { it.id != "m1" })
        runCurrent()
        assertNull("one that comes back is not selected again", vm.state.value.selection)
    }

    @Test
    fun selectedMessageEdited() = selecting { vm ->
        pick(vm, "m1")
        window().value = SampleConversations.mayaConversation.copy(
            messages = SampleConversations.mayaMessages.map {
                if (it.id == "m1") it.copy(content = MessageContent.Text("new words")) else it
            }
        )
        runCurrent()
        vm.onAction(SelectionAction.Copy)
        assertEquals(listOf("new words"), clipboard.copied)
    }

    @Test
    fun failuresAreToldOnScreenOnly() = selecting { vm ->
        actions.outcomes.emit(ActionOutcome(maya.id, ActionFailure.Star))
        actions.outcomes.emit(ActionOutcome(ChatId("other"), ActionFailure.Revoke))
        runCurrent()
        vm.onTop(false)
        actions.outcomes.emit(ActionOutcome(maya.id, ActionFailure.Revoke))
        runCurrent()
        assertEquals(listOf(R.string.conv_star_failed), failed())
    }

    /** AC-17: the core has put the pill back by then. */
    @Test
    fun aRefusedReactionIsSaid() = selecting { _ ->
        actions.outcomes.emit(ActionOutcome(maya.id, ActionFailure.React))
        runCurrent()
        assertEquals(listOf(R.string.conv_react_failed), failed())
    }

    private fun pin(id: String, text: String = "text $id") =
        Pin(id, 1_000L, Long.MAX_VALUE, text, emptyList(), byMe = true, by = null)

    private fun TestScope.pinned(vararg all: Pin) {
        pins.pins.value = mapOf(maya.id to all.toList())
        runCurrent()
    }

    private val failedOne = SampleConversations.mayaMessages.last { it.fromMe }.copy(id = "f", receipt = Receipt.Failed)

    /** AC-12: it surely never left, so no connection is needed. */
    @Test
    fun aFailedMessageGoesAtOnceOffline() = selecting(SampleConversations.mayaMessages + failedOne) { vm ->
        link.state.value = CoreState.Running(LinkStatus.Connecting)
        pick(vm, "f")
        assertTrue(vm.state.value.selection!!.deletes)
        vm.onAction(SelectionAction.Delete)
        runCurrent()
        assertEquals(PanelUi.Delete(1, everyone = false), vm.state.value.panel)
        vm.onDeleteForMe()
        assertEquals(listOf<Call>(Call.DeleteHere(maya.id, listOf("f"))), actions.calls)
        assertTrue(failed().isEmpty())
    }

    /** A text without an answer for a minute may have arrived: it is deleted through WhatsApp, while connected. */
    @Test
    fun anUnsureOneGoesThroughWhatsApp() {
        val waiting = failedOne.copy(receipt = Receipt.Pending, timeMs = SampleConversations.mayaMessages[0].timeMs)
        composer.waiting.value = emptySet()
        selecting(SampleConversations.mayaMessages + waiting) { vm ->
            pick(vm, "f")
            vm.onAction(SelectionAction.Delete)
            runCurrent()
            vm.onDeleteForMe()
            assertEquals(listOf<Call>(Call.DeleteForMe(maya.id, listOf("f"))), actions.calls)
            // While a message waits the screen's clock ticks, and the test would never be idle.
            window().value = SampleConversations.mayaConversation
            runCurrent()
        }
    }

    @Test
    fun aMixedDeleteGoesBothWays() = selecting(SampleConversations.mayaMessages + failedOne) { vm ->
        pick(vm, "m1", "f")
        vm.onAction(SelectionAction.Delete)
        runCurrent()
        vm.onDeleteForMe()
        assertEquals(
            listOf(Call.DeleteHere(maya.id, listOf("f")), Call.DeleteForMe(maya.id, listOf("m1"))),
            actions.calls
        )
        link.state.value = CoreState.Running(LinkStatus.Connecting)
        pick(vm, "m1", "f")
        assertFalse(vm.state.value.selection!!.deletes)
    }

    /** AC-18: the picker opens for the messages in the chat's order; the selection stays until one is sent. */
    @Test
    fun forwardOpensThePickerAndKeepsTheSelection() = selecting { vm ->
        pick(vm, "m3", "m1")
        vm.onAction(SelectionAction.Forward)
        runCurrent()
        val opened = effects.filterIsInstance<SelectionEffect.OpenForward>().map { it.request }
        assertEquals(listOf(ForwardRequest(maya.id, listOf("m1", "m3"), labelled = true)), opened)
        assertEquals(2, vm.state.value.selection!!.ids.size)
        forwards.started.emit(ChatId("other"))
        runCurrent()
        assertEquals(2, vm.state.value.selection!!.ids.size)
        forwards.started.emit(maya.id)
        runCurrent()
        assertNull(vm.state.value.selection)
        pick(vm, "m3")
        vm.onAction(SelectionAction.Forward)
        runCurrent()
        assertFalse("the owner's own words", (effects.last() as SelectionEffect.OpenForward).request.labelled)
    }

    /** One that ends under the picker or the viewer is told once the chat is on screen again. */
    @Test
    fun aForwardIsToldOnScreen() = selecting { vm ->
        vm.onTop(false)
        forwards.outcomes.value = listOf(ForwardOutcome(maya.id, 2), ForwardOutcome(ChatId("other"), 1))
        runCurrent()
        assertTrue(effects.isEmpty())
        vm.onTop(true)
        runCurrent()
        assertEquals(listOf<SelectionEffect>(SelectionEffect.Forwarded(2)), effects)
        assertEquals(1, forwards.outcomes.value.size)
    }

    /** AC-20. */
    @Test
    fun aFourthPin() = selecting { vm ->
        pick(vm, "m1")
        vm.onAction(SelectionAction.Pin)
        runCurrent()
        assertEquals(PanelUi.PinTime, vm.state.value.panel)
        vm.onPin(PinFor.Day)
        runCurrent()
        assertEquals(listOf(FakePinRepository.Call(MessageRef(maya.id, "m1"), PinFor.Day)), pins.calls)
        assertNull(vm.state.value.selection)
        pinned(pin("m2"), pin("m3"), pin("m4"))
        pick(vm, "m1")
        vm.onAction(SelectionAction.Pin)
        runCurrent()
        assertNull(vm.state.value.panel)
        assertEquals(listOf(R.string.conv_pin_full), failed())
    }

    /** Review of change 022: another's third pin arrives while the question stands there. */
    @Test
    fun aPinWhileTheQuestionStands() = selecting { vm ->
        pinned(pin("m2"), pin("m3"))
        pick(vm, "m1")
        vm.onAction(SelectionAction.Pin)
        pinned(pin("m2"), pin("m3"), pin("m4"))
        vm.onPin(PinFor.Day)
        runCurrent()
        assertTrue(pins.calls.isEmpty())
        assertEquals(listOf(R.string.conv_pin_full), failed())
    }

    @Test
    fun unpinAndWhatFails() = selecting { vm ->
        pinned(pin("m2"))
        pick(vm, "m2")
        assertTrue(SelectionAction.Unpin in vm.state.value.selection!!.actions)
        vm.onAction(SelectionAction.Unpin)
        assertEquals(listOf(FakePinRepository.Call(MessageRef(maya.id, "m2"), null)), pins.calls)
        pins.outcomes.emit(PinFailure(maya.id, pinning = true))
        pins.outcomes.emit(PinFailure(maya.id, pinning = false))
        pins.outcomes.emit(PinFailure(ChatId("other"), pinning = false))
        runCurrent()
        assertEquals(listOf(R.string.conv_pin_failed, R.string.conv_unpin_failed), failed())
    }

    /** AC-21: the newest first, then the next at each tap, round to the first. */
    @Test
    fun theBannerGoesRound() = selecting { vm ->
        assertNull(vm.state.value.banner)
        pinned(pin("m3"), pin("m1"))
        assertEquals(BannerUi("m3", "text m3", 1, 2), vm.state.value.banner)
        vm.onBanner()
        runCurrent()
        assertEquals("m3", conversations.jumpedTo?.id)
        assertEquals(BannerUi("m1", "text m1", 2, 2), vm.state.value.banner)
        vm.onBanner()
        runCurrent()
        assertEquals(1, vm.state.value.banner!!.index)
        vm.onPickPin("m1")
        runCurrent()
        assertEquals(2, vm.state.value.banner!!.index)
        // Its pin ends: the newest shows again.
        pinned(pin("m3"))
        assertEquals(BannerUi("m3", "text m3", 1, 1), vm.state.value.banner)
        // Tapped, and then something newer is pinned: that one shows.
        vm.onBanner()
        pinned(pin("m4"), pin("m3"))
        assertEquals(BannerUi("m4", "text m4", 1, 2), vm.state.value.banner)
    }

    @Test
    fun aPinsMentionIsNamed() = selecting { vm ->
        conversations.contacts.value = SampleConversations.contacts
        val mention = MentionRef("15550002222", SampleConversations.JONAS)
        pinned(pin("m1", "*Ask* @15550002222\nat seven").copy(mentions = listOf(mention)))
        assertEquals("Ask @Jonas Weber at seven", vm.state.value.banner!!.text)
    }

    @Test
    fun theListOfPinsClosesWithTheLast() = selecting { vm ->
        pinned(pin("m3"), pin("m1").copy(byMe = false, by = SampleConversations.JONAS))
        conversations.contacts.value = SampleConversations.contacts
        vm.onPins()
        runCurrent()
        val rows = (vm.state.value.panel as PanelUi.Pins).rows
        assertEquals(listOf(true to null, false to "Jonas Weber"), rows.map { it.own to it.by })
        pinned()
        assertNull(vm.state.value.panel)
        pinned(pin("m2"))
        assertNull("it does not come back by itself", vm.state.value.panel)
    }

    @Test
    fun infoOpensAndEndsTheSelection() = selecting { vm ->
        link.state.value = CoreState.Running(LinkStatus.Connecting)
        pick(vm, "m3")
        vm.onAction(SelectionAction.Info)
        runCurrent()
        assertEquals(listOf<SelectionEffect>(SelectionEffect.OpenInfo(MessageRef(maya.id, "m3"))), effects)
        assertNull(vm.state.value.selection)
    }

    @Test
    fun whoReactedAndTakingItBack() = selecting { vm ->
        vm.onReactionsTap(SampleConversations.mayaMessages.first { it.id == "m3" })
        runCurrent()
        assertEquals(1, (vm.state.value.panel as PanelUi.Reactions).rows.size)
        vm.onRemoveReaction()
        assertEquals(listOf<Call>(Call.React(MessageRef(maya.id, "m3"), null)), actions.calls)
        vm.onReactionsTap(SampleConversations.mayaMessages.first { it.id == "m3" })
        window().value = SampleConversations.mayaConversation.copy(
            messages = SampleConversations.mayaMessages.map { it.copy(reactions = emptyList()) }
        )
        runCurrent()
        assertNull("the last one went", vm.state.value.panel)
        window().value = SampleConversations.mayaConversation
        runCurrent()
        assertNull("closed for good", vm.state.value.panel)
    }

    @Test
    fun aQuoteThatIsGone() = selecting { vm ->
        vm.onQuoteTap(SampleConversations.mayaMessages.first { it.id == "m3" })
        assertEquals(MessageRef(maya.id, "m1"), conversations.jumpedTo)
        for ((state, words) in listOf(
            JumpState.Missing to R.string.conv_message_missing,
            JumpState.Failed to R.string.conv_message_not_loaded
        )) {
            window().value = window().value.copy(jump = Jump(MessageRef(maya.id, "m1"), state))
            runCurrent()
            assertEquals(words, failed().last())
            assertNull(window().value.jump)
        }
    }

    /** A page more would push the newest messages out of a full window, and what is selected with them. */
    @Test
    fun selectingHoldsAFullWindow() {
        val first = SampleConversations.mayaMessages.first()
        // One page more would pass the cap.
        val size = ConversationStore.WINDOW_CAP - 20
        val full = List(size) { first.copy(id = "x$it", timeMs = first.timeMs + it) }
        selecting(full) { vm ->
            pick(vm, "x${size - 1}")
            vm.onTopReached()
            assertEquals(0, conversations.count("loadOlder"))
            vm.onEndSelection()
            vm.onTopReached()
            assertEquals(1, conversations.count("loadOlder"))
        }
    }

    @Test
    fun sendingAfterAFarJumpReadsTheNewestAgain() = selecting { vm ->
        vm.onValueChange(TextFieldValue("Hi"))
        vm.onSend()
        assertEquals(0, conversations.count("reopenNewest"))
        window().value = window().value.copy(newestTrimmed = true)
        runCurrent()
        vm.onValueChange(TextFieldValue("Hi"))
        vm.onSend()
        assertEquals(1, conversations.count("reopenNewest"))
    }

    /** Review of change 022: a jump for a reply that was left leads to no reply later. */
    @Test
    fun aReplyLeftOnTheWayStaysLeft() = selecting { vm ->
        val m1 = MessageRef(maya.id, "m1")
        window().value = window().value.copy(messages = SampleConversations.mayaMessages.filter { it.id != "m1" })
        replies.ask(m1)
        runCurrent()
        window().value = window().value.copy(jump = Jump(m1, JumpState.Loading))
        runCurrent()
        window().value = window().value.copy(jump = null)
        runCurrent()
        window().value = SampleConversations.mayaConversation.copy(jump = Jump(m1, JumpState.Ready))
        runCurrent()
        assertEquals(Mode.Normal, vm.composerUi.value.mode)
    }

    /** AC-14: Reply in the viewer opens the reply here, once this chat is on screen again. */
    @Test
    fun replyFromTheViewer() = selecting { vm ->
        vm.onTop(false)
        replies.ask(MessageRef(maya.id, "m4"))
        runCurrent()
        assertEquals(Mode.Normal, vm.composerUi.value.mode)
        vm.onTop(true)
        runCurrent()
        assertEquals("m4", (vm.composerUi.value.mode as Mode.Reply).id)
        assertTrue(vm.composerUi.value.wantsFocus)
        assertNull(replies.asked.value)
    }

    /** The album reaches further back than the window: the chat goes there first. */
    @Test
    fun replyFromTheViewerToAnOlderPhoto() = selecting { vm ->
        val ref = MessageRef(maya.id, "old")
        replies.ask(ref)
        runCurrent()
        assertEquals(ref, conversations.jumpedTo)
        val old = SampleConversations.mayaMessages.first().copy(id = "old", timeMs = 0L)
        window().value = window().value.copy(
            messages = listOf(old) + SampleConversations.mayaMessages,
            jump = Jump(ref, JumpState.Ready)
        )
        runCurrent()
        assertEquals("old", (vm.composerUi.value.mode as Mode.Reply).id)
    }

    @Test
    fun replyFromTheViewerThatFindsNothing() = selecting { vm ->
        val ref = MessageRef(maya.id, "old")
        replies.ask(ref)
        runCurrent()
        window().value = window().value.copy(jump = Jump(ref, JumpState.Missing))
        runCurrent()
        assertEquals(Mode.Normal, vm.composerUi.value.mode)
        assertEquals(listOf(R.string.conv_message_missing), failed())
        replies.ask(MessageRef(ChatId("other"), "x"))
        runCurrent()
        assertNull("another chat's is dropped", replies.asked.value)
        assertEquals(Mode.Normal, vm.composerUi.value.mode)
    }

    /** AC-16 and AC-17 (spec 028): it ends the selection; the place of the copy is said, a failure felt too. */
    @Test
    fun savesAndShares() {
        val attachment = Attachment("application/pdf", 5L, null, null, null, "map.pdf", null, "/files/map.pdf", null)
        val file = SampleConversations.mayaMessages.last().copy(
            id = "file",
            content = MessageContent.Media(MediaKind.Document, attachment, null)
        )
        val done = mutableListOf<String>()
        var saved: SaveResult = SaveResult.Saved("Download/ZapFast")
        var shared = Handover.Chooser
        keeper = keeping(
            { path, kind, name, _, _ -> saved.also { done += "$path $kind $name" } },
            { path, _, name -> shared.also { done += "$path $name" } }
        )
        selecting(SampleConversations.mayaMessages + file) { vm ->
            val felt = mutableListOf<Unit>()
            backgroundScope.launch { vm.failures.collect { felt += it } }
            fun act(action: SelectionAction) {
                pick(vm, "file")
                assertTrue(action in vm.state.value.selection!!.actions)
                vm.onAction(action)
                runCurrent()
                assertNull(vm.state.value.selection)
            }
            act(SelectionAction.Save)
            act(SelectionAction.Share)
            assertEquals(listOf<SelectionEffect>(SelectionEffect.Saved("Download/ZapFast")), effects)
            assertEquals(listOf("/files/map.pdf Document map.pdf", "/files/map.pdf map.pdf"), done)
            assertTrue(felt.isEmpty())
            saved = SaveResult.StorageFull
            shared = Handover.NoApp
            act(SelectionAction.Save)
            act(SelectionAction.Share)
            assertEquals(listOf(R.string.media_storage_full, R.string.media_share_failed), failed())
            assertEquals(2, felt.size)
        }
    }
}
