package com.xenostar.zapfast.feature.conversation

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.xenostar.zapfast.core.model.Attachment
import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.ChatKind
import com.xenostar.zapfast.core.model.ChatMessage
import com.xenostar.zapfast.core.model.ChatSummary
import com.xenostar.zapfast.core.model.EditFailure
import com.xenostar.zapfast.core.model.LinkCard
import com.xenostar.zapfast.core.model.MediaKind
import com.xenostar.zapfast.core.model.MessageContent
import com.xenostar.zapfast.core.model.MessageRef
import com.xenostar.zapfast.core.model.PreviewAnswer
import com.xenostar.zapfast.core.model.Receipt
import com.xenostar.zapfast.core.model.Refusal
import com.xenostar.zapfast.core.model.SendRefusal
import com.xenostar.zapfast.core.model.Writable
import com.xenostar.zapfast.core.testing.FakeComposerRepository
import com.xenostar.zapfast.core.testing.FakeComposerRepository.Call
import com.xenostar.zapfast.feature.conversation.ComposerUi.Mode
import com.xenostar.zapfast.feature.conversation.ComposerUi.PreviewUi
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Plan 018, "ComposerController": AC-2 to AC-12 and AC-17's rules, on a fake repository and the test clock. */
@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class ComposerControllerTest {
    private val chat = ChatId("15550001111@s.whatsapp.net")
    private val repository = FakeComposerRepository()
    private val maya = ChatSummary(chat, "Maya Rodriguez", ChatKind.Direct, 0L, 0, false, null, null, false, null)

    private fun TestScope.controller(connected: Boolean = true, window: List<ChatMessage> = emptyList()) =
        ComposerController(chat, backgroundScope, TestClock(this), repository).also {
            it.update(maya, connected, setOf("15550000000@s.whatsapp.net"), window) { m -> m.senderName }
            runCurrent()
        }

    private fun ComposerController.type(text: String) = onValueChange(TextFieldValue(text, TextRange(text.length)))

    private fun sends() = repository.calls.filterIsInstance<Call.Send>()

    private fun typing() = repository.calls.filterIsInstance<Call.Composing>().map { it.on }

    private fun TestScope.message(
        id: String,
        text: String,
        fromMe: Boolean = true,
        receipt: Receipt = Receipt.Read,
        ageMs: Long = 60_000L
    ) = ChatMessage(
        id,
        chat,
        if (fromMe) "me" else chat.value,
        if (fromMe) null else "Maya",
        fromMe,
        BASE + testScheduler.currentTime - ageMs,
        MessageContent.Text(text),
        receipt
    )

    @Test
    fun sendClearsAndSends() = runTest {
        val composer = controller()
        val scrolled = async(start = CoroutineStart.UNDISPATCHED) { composer.scrollToBottom.first() }
        composer.type("  See you at 7  ")
        assertTrue(composer.ui.value.canSend)
        composer.send()
        runCurrent()
        assertEquals(listOf(Call.Send(chat, "See you at 7", null, null)), sends())
        assertEquals("", composer.ui.value.value.text)
        assertEquals(Call.SaveDraft(chat, ""), repository.calls.last { it is Call.SaveDraft })
        scrolled.await()
    }

    @Test
    fun blankTextKeepsMic() = runTest {
        val composer = controller()
        composer.type(" \n \n ")
        assertFalse(composer.ui.value.hasText)
        assertFalse(composer.ui.value.canSend)
        composer.send()
        assertTrue(sends().isEmpty())
    }

    @Test
    fun doubleTapSendsOnce() = runTest {
        val composer = controller()
        composer.type("Hi")
        composer.send()
        composer.send()
        assertEquals(1, sends().size)
    }

    @Test
    fun capsAt65536() = runTest {
        val composer = controller()
        composer.type("a".repeat(70_000))
        assertEquals(65_536, composer.ui.value.value.text.length)
        // A surrogate pair across the limit is not split.
        composer.type("a".repeat(65_535) + "😀")
        assertEquals(65_535, composer.ui.value.value.text.length)
    }

    @Test
    fun longTextSentWhole() = runTest {
        val composer = controller()
        val long = "word ".repeat(10_000).trim()
        composer.type(long)
        composer.send()
        assertEquals(long, sends().single().text)
    }

    @Test
    fun textSentAsTyped() = runTest {
        val composer = controller()
        for (text in listOf("Ça va très bien", "مرحبا", "👍👍", "*bold* _italic_")) {
            composer.type(text)
            composer.send()
        }
        assertEquals(listOf("Ça va très bien", "مرحبا", "👍👍", "*bold* _italic_"), sends().map { it.text })
    }

    @Test
    fun coreNotRunningKeepsText() = runTest {
        repository.running = false
        val composer = controller()
        val snack = async(start = CoroutineStart.UNDISPATCHED) { composer.snackbars.first() }
        composer.type("Hi")
        composer.send()
        assertEquals("Hi", composer.ui.value.value.text)
        assertEquals(R.string.conv_refused_other, snack.await())
    }

    /** AC-5: the text comes back with its reply; the snackbar names the reason. */
    @Test
    fun refusalRestoresTextAndReply() = runTest {
        val original = message("q", "Trail conditions?", fromMe = false)
        val composer = controller(window = listOf(original))
        val snack = async(start = CoroutineStart.UNDISPATCHED) { composer.snackbars.first() }
        composer.type("draft")
        repository.refusals.tryEmit(SendRefusal(chat, "Hello", "q", Refusal.Blocked))
        runCurrent()
        assertEquals("draft\nHello", composer.ui.value.value.text)
        assertEquals(Mode.Reply("q", "Maya", "Trail conditions?"), composer.ui.value.mode)
        assertEquals(R.string.conv_refused_blocked, snack.await())
    }

    @Test
    fun refusalSnackbarPerReason() = runTest {
        val composer = controller()
        val snacks = mutableListOf<Int>()
        backgroundScope.launchCollect(composer, snacks)
        for (reason in Refusal.entries) repository.refusals.tryEmit(SendRefusal(chat, "x", null, reason))
        runCurrent()
        assertEquals(
            listOf(
                R.string.conv_refused_blocked,
                R.string.conv_refused_quote,
                R.string.conv_refused_other,
                R.string.conv_refused_other
            ),
            snacks
        )
    }

    @Test
    fun refusalInEditModeJoinsPutAside() = runTest {
        val mine = message("1", "Old")
        val composer = controller(window = listOf(mine))
        composer.type("aside")
        composer.edit(mine)
        repository.refusals.tryEmit(SendRefusal(chat, "Back", null, Refusal.Other))
        runCurrent()
        assertEquals("Old", composer.ui.value.value.text)
        composer.cancel()
        assertEquals("aside\nBack", composer.ui.value.value.text)
        assertEquals("aside\nBack", repository.drafts.value[chat])
    }

    @Test
    fun replyNames() = runTest {
        val theirs = message("2", "Photo time", fromMe = false)
        val mine = message("1", "Mine")
        val composer = controller(window = listOf(theirs, mine))
        composer.reply(mine)
        assertEquals(Mode.Reply("1", null, "Mine"), composer.ui.value.mode)
        composer.reply(theirs)
        assertEquals(Mode.Reply("2", "Maya", "Photo time"), composer.ui.value.mode)
        composer.type("Yes")
        composer.send()
        assertEquals("2", sends().single().quoteId)
        assertEquals(Mode.Normal, composer.ui.value.mode)
    }

    /** AC-8: edit fills the field, saves, and the earlier text comes back. */
    @Test
    fun editFlow() = runTest {
        val mine = message("1", "Old text")
        val composer = controller(window = listOf(mine))
        composer.type("half typed")
        composer.edit(mine)
        assertEquals(Mode.Edit("1", "Old text"), composer.ui.value.mode)
        assertEquals("Old text", composer.ui.value.value.text)
        assertEquals("half typed", repository.drafts.value[chat])
        composer.type("New text")
        composer.save()
        assertTrue(Call.Edit(chat, "1", "New text") in repository.calls)
        assertEquals(Mode.Normal, composer.ui.value.mode)
        assertEquals("half typed", composer.ui.value.value.text)
    }

    @Test
    fun editUnchangedCloses() = runTest {
        val mine = message("1", "Same")
        val composer = controller(window = listOf(mine))
        composer.edit(mine)
        composer.save()
        assertEquals(Mode.Normal, composer.ui.value.mode)
        assertTrue(repository.calls.none { it is Call.Edit })
    }

    @Test
    fun editEmptyDisablesSave() = runTest {
        val mine = message("1", "Text")
        val composer = controller(window = listOf(mine))
        composer.edit(mine)
        composer.type("  ")
        assertFalse(composer.ui.value.canSend)
        composer.save()
        assertTrue(repository.calls.none { it is Call.Edit })
        assertTrue(composer.ui.value.mode is Mode.Edit)
    }

    /** AC-9: offline and late saves stay in edit mode with a snackbar. */
    @Test
    fun editOfflineAndExpired() = runTest {
        val mine = message("1", "Text", ageMs = 14 * 60_000L)
        val composer = controller(connected = false, window = listOf(mine))
        val snacks = mutableListOf<Int>()
        backgroundScope.launchCollect(composer, snacks)
        composer.edit(mine)
        composer.type("New")
        composer.save()
        runCurrent()
        composer.update(maya, true, emptySet(), listOf(mine)) { null }
        advanceTimeBy(2 * 60_000L)
        composer.save()
        runCurrent()
        assertEquals(listOf(R.string.conv_edit_offline, R.string.conv_edit_expired), snacks)
        assertTrue(composer.ui.value.mode is Mode.Edit)
        assertTrue(repository.calls.none { it is Call.Edit })
    }

    @Test
    fun editExpiredAtMenu() = runTest {
        val old = message("1", "Text", ageMs = 16 * 60_000L)
        val composer = controller(window = listOf(old))
        val snack = async(start = CoroutineStart.UNDISPATCHED) { composer.snackbars.first() }
        assertFalse(composer.editable(old))
        assertFalse(composer.editable(message("2", "Theirs", fromMe = false)))
        assertFalse(composer.editable(message("3", "Pending", receipt = Receipt.Pending)))
        composer.edit(old)
        assertEquals(R.string.conv_edit_expired, snack.await())
        assertEquals(Mode.Normal, composer.ui.value.mode)
    }

    @Test
    fun editFailedSnackbar() = runTest {
        val composer = controller()
        val snacks = mutableListOf<Int>()
        backgroundScope.launchCollect(composer, snacks)
        repository.editFailures.tryEmit(EditFailure(MessageRef(chat, "1"), blocked = false))
        repository.editFailures.tryEmit(EditFailure(MessageRef(chat, "1"), blocked = true))
        runCurrent()
        assertEquals(listOf(R.string.conv_edit_failed, R.string.conv_refused_blocked), snacks)
    }

    /** AC-10: a draft is stored a second after the last change and on leaving; a send cancels the store. */
    @Test
    fun draftStoredAfterOneSecondAndOnLeave() = runTest {
        val composer = controller()
        composer.type("Lat")
        advanceTimeBy(500)
        composer.type("Later")
        advanceTimeBy(900)
        assertNull(repository.drafts.value[chat])
        advanceTimeBy(200)
        assertEquals("Later", repository.drafts.value[chat])
        composer.type("Later on")
        composer.leave()
        assertEquals("Later on", repository.drafts.value[chat])
    }

    @Test
    fun sendCancelsPendingStore() = runTest {
        val composer = controller()
        composer.type("Hi")
        composer.send()
        advanceTimeBy(2_000)
        assertTrue(repository.calls.filterIsInstance<Call.SaveDraft>().all { it.text.isEmpty() })
    }

    @Test
    fun restoredDraftNoTypingNoFetch() = runTest {
        repository.drafts.value = mapOf(chat to "https://trails.example.org/eagle-ridge")
        val composer = controller()
        advanceTimeBy(10_000)
        assertEquals("https://trails.example.org/eagle-ridge", composer.ui.value.value.text)
        assertTrue(repository.calls.isEmpty())
        composer.leave()
        assertTrue(repository.calls.none { it is Call.SaveDraft })
    }

    @Test
    fun arrivalKeepsDraft() = runTest {
        val composer = controller()
        composer.type("Typing")
        composer.update(maya, true, emptySet(), listOf(message("9", "New", fromMe = false))) { null }
        assertEquals("Typing", composer.ui.value.value.text)
    }

    /** AC-11: typing on, again every 10 s while typing goes on, off 4 s after the last change. */
    @Test
    fun typingTimeline() = runTest {
        val composer = controller()
        repeat(13) {
            composer.type("a".repeat(it + 1))
            advanceTimeBy(2_000)
        }
        // Changes at 0, 2, …, 24 s: on at 0, again at 10 and 20, off at 28.
        advanceTimeBy(3_000)
        runCurrent()
        assertEquals(listOf(true, true, true, false), typing())
    }

    @Test
    fun noTypingWhenRestoredEditSelfOrOffline() = runTest {
        val offline = controller(connected = false)
        offline.type("Hi")
        assertTrue(typing().isEmpty())
        val self = ComposerController(chat, backgroundScope, TestClock(this), repository)
        self.update(maya, true, setOf(chat.value), emptyList()) { null }
        self.type("Hi")
        assertTrue(typing().isEmpty())
        val mine = message("1", "Text")
        val editing = controller(window = listOf(mine))
        editing.edit(mine)
        editing.type("Changed")
        assertTrue(typing().isEmpty())
    }

    @Test
    fun typingStopsWhenEmptiedOrSent() = runTest {
        val composer = controller()
        composer.type("Hi")
        composer.type("")
        composer.type("Again")
        composer.send()
        assertEquals(listOf(true, false, true, false), typing())
    }

    /** AC-12: a link's card is asked for half a second after the last change. */
    @Test
    fun previewFetchAfterPause() = runTest {
        repository.previewsDisabled.value = false
        val composer = controller()
        val url = "https://trails.example.org/eagle-ridge"
        composer.type("Look $url")
        advanceTimeBy(400)
        assertTrue(repository.calls.none { it is Call.FetchPreview })
        advanceTimeBy(200)
        assertEquals(Call.FetchPreview(url), repository.calls.last { it is Call.FetchPreview })
        assertEquals(PreviewUi.Loading(url), composer.ui.value.preview)
        val card = LinkCard(url, "Eagle Ridge Trail — conditions", null, null)
        repository.previews.tryEmit(PreviewAnswer("https://other.example", card))
        runCurrent()
        assertEquals(PreviewUi.Loading(url), composer.ui.value.preview)
        repository.previews.tryEmit(PreviewAnswer(url, card))
        runCurrent()
        assertEquals(PreviewUi.Shown(card), composer.ui.value.preview)
        composer.send()
        assertEquals(card, sends().single().card)
    }

    @Test
    fun previewNothingAndTimeout() = runTest {
        repository.previewsDisabled.value = false
        val composer = controller()
        composer.type("https://a.example")
        advanceTimeBy(600)
        repository.previews.tryEmit(PreviewAnswer("https://a.example", null))
        runCurrent()
        assertNull(composer.ui.value.preview)
        composer.type("https://b.example")
        advanceTimeBy(600)
        assertEquals(PreviewUi.Loading("https://b.example"), composer.ui.value.preview)
        advanceTimeBy(6_100)
        assertNull(composer.ui.value.preview)
    }

    @Test
    fun loadingPreviewNotSent() = runTest {
        repository.previewsDisabled.value = false
        val composer = controller()
        composer.type("https://a.example")
        advanceTimeBy(600)
        composer.send()
        assertNull(sends().single().card)
    }

    @Test
    fun previewDismissedStaysDismissed() = runTest {
        repository.previewsDisabled.value = false
        val composer = controller()
        composer.type("https://a.example")
        advanceTimeBy(600)
        composer.closePreview()
        composer.type("https://a.example ok")
        advanceTimeBy(600)
        assertNull(composer.ui.value.preview)
        assertEquals(1, repository.calls.count { it is Call.FetchPreview })
    }

    @Test
    fun previewDisabledAndNotInEdit() = runTest {
        repository.previewsDisabled.value = true
        val composer = controller()
        composer.type("https://a.example")
        advanceTimeBy(600)
        assertTrue(repository.calls.none { it is Call.FetchPreview })
        repository.previewsDisabled.value = false
        runCurrent()
        val mine = message("1", "https://b.example")
        composer.edit(mine)
        composer.type("https://c.example")
        advanceTimeBy(600)
        assertTrue(repository.calls.none { it is Call.FetchPreview })
    }

    @Test
    fun becomingNotWritableClosesEdit() = runTest {
        val mine = message("1", "Text")
        val composer = controller(window = listOf(mine))
        composer.type("aside")
        composer.edit(mine)
        repository.blocked.value = setOf(chat.value)
        runCurrent()
        assertEquals(Writable.Blocked, composer.ui.value.writable)
        assertEquals(Mode.Normal, composer.ui.value.mode)
        assertEquals("aside", composer.ui.value.value.text)
        composer.send()
        assertTrue(sends().isEmpty())
    }

    @Test
    fun killDuringEditKeepsPutAsideDraft() = runTest {
        val mine = message("1", "Text")
        val composer = controller(window = listOf(mine))
        composer.type("aside")
        composer.edit(mine)
        composer.type("changed")
        composer.leave()
        assertEquals("aside", repository.drafts.value[chat])
    }

    /** AC-5b: offline, a send is accepted like any other; the outbox holds it. */
    @Test
    fun offlineSendIsAccepted() = runTest {
        val composer = controller(connected = false)
        composer.type("Later")
        composer.send()
        assertEquals(listOf("Later"), sends().map { it.text })
        assertEquals("", composer.ui.value.value.text)
    }

    @Test
    fun manySendsInOrder() = runTest {
        val composer = controller()
        for (n in 1..5) {
            composer.type("Message $n")
            composer.send()
        }
        assertEquals((1..5).map { "Message $it" }, sends().map { it.text })
    }

    /** AC-17: a reply to a message outside the loaded window still sends its id. */
    @Test
    fun replyOutsideWindowSendsQuoteId() = runTest {
        val composer = controller(window = emptyList())
        composer.reply(message("old", "From last year", fromMe = false))
        composer.type("Still true")
        composer.send()
        assertEquals("old", sends().single().quoteId)
    }

    @Test
    fun putAsideComesBack() = runTest {
        val mine = message("1", "Old")
        val composer = controller(window = listOf(mine))
        composer.type("half typed")
        composer.edit(mine)
        composer.cancel()
        assertEquals("half typed", composer.ui.value.value.text)
        assertEquals(Mode.Normal, composer.ui.value.mode)
    }

    /** AC-17: leaving one chat for another stores the first chat's draft. */
    @Test
    fun switchingChatsStoresDraft() = runTest {
        val first = controller()
        first.type("For Maya")
        first.leave()
        val other = ChatId("15550002222@s.whatsapp.net")
        val second = ComposerController(other, backgroundScope, TestClock(this), repository)
        runCurrent()
        assertEquals("For Maya", repository.drafts.value[chat])
        assertEquals("", second.ui.value.value.text)
    }

    /** Review finding: a cursor or composition change is not typing, so a tapped restored draft sends nothing. */
    @Test
    fun cursorMoveIsNotTyping() = runTest {
        repository.drafts.value = mapOf(chat to "https://trails.example.org/eagle-ridge")
        val composer = controller()
        composer.onValueChange(TextFieldValue("https://trails.example.org/eagle-ridge", TextRange(0)))
        composer.onValueChange(TextFieldValue("https://trails.example.org/eagle-ridge", TextRange(3), TextRange(0, 5)))
        advanceTimeBy(10_000)
        assertTrue(repository.calls.isEmpty())
        assertEquals(TextRange(3), composer.ui.value.value.selection)
    }

    /** Spec "Handed back": a card the owner closed before sending is not fetched again. */
    @Test
    fun handedBackKeepsClosedCardClosed() = runTest {
        val composer = controller()
        composer.type("https://a.example")
        advanceTimeBy(600)
        composer.closePreview()
        composer.send()
        repository.refusals.tryEmit(SendRefusal(chat, "https://a.example", null, Refusal.Other))
        advanceTimeBy(600)
        assertEquals(1, repository.calls.count { it is Call.FetchPreview })
        assertNull(composer.ui.value.preview)
    }

    @Test
    fun saveTrimsTheText() = runTest {
        val mine = message("1", "Hello")
        val composer = controller(window = listOf(mine))
        composer.edit(mine)
        composer.type("Hello \n")
        composer.save()
        assertTrue(repository.calls.none { it is Call.Edit })
        composer.edit(mine)
        composer.type("  Hi  ")
        composer.save()
        assertTrue(Call.Edit(chat, "1", "Hi") in repository.calls)
    }

    @Test
    fun retryWhenCoreNotRunningSaysSo() = runTest {
        repository.running = false
        val composer = controller()
        val snack = async(start = CoroutineStart.UNDISPATCHED) { composer.snackbars.first() }
        composer.retry(message("9", "And the map", receipt = Receipt.Failed))
        assertEquals(R.string.conv_refused_other, snack.await())
    }

    private fun TestScope.failures(composer: ComposerController): () -> Int {
        var seen = 0
        backgroundScope.launch { composer.failures.collect { seen++ } }
        runCurrent()
        return {
            runCurrent()
            seen
        }
    }

    /** AC-7 (spec 025): what the send button is told, and that a refusal at the tap is told only there. */
    @Test
    fun sendSaysWhatBecameOfIt() = runTest {
        val composer = controller()
        val failures = failures(composer)
        assertNull("no text", composer.send())
        composer.type("Hi")
        repository.running = false
        assertEquals("refused", false, composer.send())
        repository.running = true
        assertEquals("sent", true, composer.send())
        assertNull("a double tap", composer.send())
        assertEquals(0, failures())
    }

    @Test
    fun saveSaysWhatBecameOfIt() = runTest {
        val message = message("m1", "Old", ageMs = 0L)
        val composer = controller(window = listOf(message))
        val failures = failures(composer)
        assertNull("not editing", composer.save())
        composer.edit(message)
        composer.type(" ")
        assertNull("blank", composer.save())
        composer.type("Old")
        assertEquals("unchanged", true, composer.save())
        composer.edit(message)
        composer.type("New")
        composer.update(maya, false, emptySet(), listOf(message)) { null }
        assertEquals("offline", false, composer.save())
        composer.update(maya, true, emptySet(), listOf(message)) { null }
        advanceTimeBy(ComposerController.EDIT_WINDOW_MS + 1)
        assertEquals("too late", false, composer.save())
        assertEquals(0, failures())
    }

    @Test
    fun saveOfANewTextIsTrue() = runTest {
        val message = message("m1", "Old", ageMs = 0L)
        val composer = controller(window = listOf(message))
        composer.edit(message)
        composer.type("New")
        assertEquals(true, composer.save())
    }

    /** What is known later, or has no button of its own. */
    @Test
    fun laterRefusalsAreFailures() = runTest {
        val composer = controller()
        val failures = failures(composer)
        repository.refusals.emit(SendRefusal(chat, "Hi", null, Refusal.Other))
        assertEquals("a refused send", 1, failures())
        repository.editFailures.emit(EditFailure(MessageRef(chat, "m1"), blocked = false))
        assertEquals("a refused edit", 2, failures())
        repository.running = false
        composer.retry(message("m2", "Again", receipt = Receipt.Failed))
        assertEquals("a refused retry", 3, failures())
        composer.edit(message("m3", "Old", ageMs = ComposerController.EDIT_WINDOW_MS + 1))
        assertEquals("Edit chosen too late", 4, failures())
        repository.running = true
        composer.retry(message("m2", "Again", receipt = Receipt.Failed))
        assertEquals("a retry that is sent", 4, failures())
    }

    @Test
    fun claimsItsChat() = runTest {
        controller()
        assertEquals(listOf(chat), repository.claims)
    }

    private fun kotlinx.coroutines.CoroutineScope.launchCollect(composer: ComposerController, into: MutableList<Int>) =
        launch(start = CoroutineStart.UNDISPATCHED) { composer.snackbars.collect { into += it } }

    /** The test scheduler's time as a clock. */
    private class TestClock(private val scope: TestScope) : Clock() {
        override fun getZone(): ZoneId = ZoneOffset.UTC

        override fun withZone(zone: ZoneId?): Clock = this

        override fun instant(): Instant = Instant.ofEpochMilli(BASE + scope.testScheduler.currentTime)
    }

    private companion object {
        const val BASE = 1_765_000_000_000L
    }

    /** Owner, 2026-12-24: Reply or Edit from a selection leaves a running edit first, so the draft is not lost. */
    @Test
    fun replyLeavesTheEditFirst() = runTest {
        val composer = controller()
        composer.type("my draft")
        composer.edit(message("1", "Mine"))
        composer.type("half edited")
        composer.replyInstead(message("2", "Hello", fromMe = false))
        assertEquals(Mode.Reply("2", "Maya", "Hello"), composer.ui.value.mode)
        assertEquals("my draft", composer.ui.value.value.text)
        assertTrue(composer.ui.value.wantsFocus)
        composer.focusTaken()
        assertFalse(composer.ui.value.wantsFocus)
    }

    @Test
    fun editLeavesTheEditFirst() = runTest {
        val composer = controller()
        composer.type("my draft")
        composer.edit(message("1", "Mine"))
        composer.type("half edited")
        composer.edit(message("2", "Other"))
        assertEquals("Other", composer.ui.value.value.text)
        composer.cancel()
        assertEquals("my draft", composer.ui.value.value.text)
    }

    /** A photo without a caption says what it is on the reply card, which was blank. */
    @Test
    fun replyToMedia() = runTest {
        val composer = controller()
        val attachment = Attachment("image/jpeg", 1L, null, null, null, null, null, null, null)
        val photo = message("1", "", fromMe = false)
        composer.reply(photo.copy(content = MessageContent.Media(MediaKind.Photo, attachment, null)))
        assertEquals(Mode.Reply("1", "Maya", "", MediaKind.Photo), composer.ui.value.mode)
        composer.reply(photo.copy(content = MessageContent.Media(MediaKind.Photo, attachment, "The view")))
        assertEquals(Mode.Reply("1", "Maya", "The view", MediaKind.Photo), composer.ui.value.mode)
        // A sound's length is part of its name.
        val voice = MessageContent.Media(MediaKind.Voice, attachment.copy(seconds = 42), null)
        composer.reply(photo.copy(content = voice))
        assertEquals(Mode.Reply("1", "Maya", "", MediaKind.Voice, 42), composer.ui.value.mode)
    }
}
