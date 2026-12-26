package com.xenostar.zapfast.feature.conversation.voice

import com.xenostar.zapfast.core.data.voice.OpenRequests
import com.xenostar.zapfast.core.data.voice.PauseReason
import com.xenostar.zapfast.core.data.voice.RecorderState
import com.xenostar.zapfast.core.data.voice.StartResult
import com.xenostar.zapfast.core.designsystem.haptics.ZapHaptic
import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.MessageRef
import com.xenostar.zapfast.core.model.VoiceDraftId
import com.xenostar.zapfast.core.testing.FakeVoiceNotes
import com.xenostar.zapfast.core.testing.FakeVoicePreview
import com.xenostar.zapfast.core.testing.FakeVoiceRecorder
import com.xenostar.zapfast.feature.conversation.R
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** AC-10 to AC-16 and AC-18 (spec 029): what a hold, the panel and leaving do to a recording. */
class RecordingControllerTest {
    private val chat = ChatId("chat")
    private val recorder = FakeVoiceRecorder()
    private val notes = FakeVoiceNotes(recorder)
    private val preview = FakeVoicePreview()
    private val requests = OpenRequests()
    private var reply: String? = "q"
    private val effects = mutableListOf<VoiceEffect>()
    private val sent = mutableListOf<String?>()

    private fun TestScope.controller(): RecordingController {
        val parts = voiceParts(recorder = recorder, preview = preview, notes = notes, requests = requests)
        val controller = RecordingController(chat, backgroundScope, parts, { reply }) { _, quote -> sent += quote }
        backgroundScope.launch { controller.effects.collect { effects += it } }
        runCurrent()
        return controller
    }

    private fun TestScope.hold(controller: RecordingController, vararg events: HoldEvent) {
        for (event in events) {
            controller.onHold(event, permission = true)
            runCurrent()
        }
    }

    private val felt: List<ZapHaptic> get() = effects.filterIsInstance<VoiceEffect.Haptic>().map { it.haptic }
    private val said: List<Int> get() = effects.filterIsInstance<VoiceEffect.Say>().map { it.words }

    private fun TestScope.stopsItself(reason: PauseReason) {
        recorder.state.value = RecorderState.Paused(VoiceDraftId("draft"), chat, 2_000, ByteArray(64), reason)
        runCurrent()
    }

    @Test
    fun theReplyGoesWithIt() = runTest {
        val controller = controller()
        hold(controller, HoldEvent.Down)
        assertTrue(controller.recording.value is RecordingUi.Held)
        hold(controller, HoldEvent.Released)
        assertEquals(listOf(chat to "q"), notes.sent)
        assertEquals("the reply mode ends with it", listOf("q"), sent)
        assertEquals(listOf(ZapHaptic.Confirm, ZapHaptic.Confirm), felt)
    }

    @Test
    fun underASecondShowsTheTip() = runTest {
        recorder.elapsedMs = 500
        val controller = controller()
        hold(controller, HoldEvent.Down, HoldEvent.Released)
        assertEquals(listOf(R.string.voice_too_short) to 0, said to notes.sent.size)
    }

    @Test
    fun slidingAwayDiscards() = runTest {
        val controller = controller()
        hold(controller, HoldEvent.Down, HoldEvent.Moved(0.5f, 0f), HoldEvent.Cancelled)
        assertEquals(listOf("start", "discard") to 0, recorder.calls to notes.sent.size)
        assertEquals(ZapHaptic.Reject, felt.last())
        assertEquals("the reply stays", emptyList<String>(), sent)
    }

    @Test
    fun lockedItGoesOnWithoutAFinger() = runTest {
        val controller = controller()
        hold(controller, HoldEvent.Down, HoldEvent.Locked)
        assertTrue((controller.recording.value as RecordingUi.Panel).recording)
        assertEquals(ZapHaptic.SegmentTick, felt.last())
        hold(controller, HoldEvent.Released)
        assertEquals("the finger is out of it", 0, notes.sent.size)
        controller.onPanel(PanelAction.Pause)
        runCurrent()
        val paused = controller.recording.value as RecordingUi.Panel
        assertEquals(false to true, paused.recording to paused.canResume)
        controller.onPanel(PanelAction.Preview)
        runCurrent()
        assertTrue((controller.recording.value as RecordingUi.Panel).preview!!.playing)
        controller.onPanel(PanelAction.Send)
        runCurrent()
        assertNull("it is not heard any more", preview.state.value)
        assertEquals(listOf(chat to "q"), notes.sent)
    }

    /** It reaches people: a call, or fifteen minutes, ends the hold, and lifting the finger sends nothing. */
    @Test
    fun aReleaseAfterAnInterruptionSendsNothing() = runTest {
        for (reason in PauseReason.entries) {
            val controller = controller()
            hold(controller, HoldEvent.Down)
            stopsItself(reason)
            hold(controller, HoldEvent.Released)
            assertEquals("$reason", 0, notes.sent.size)
            val panel = controller.recording.value as RecordingUi.Panel
            assertEquals("$reason", reason != PauseReason.Cap, panel.canResume)
            recorder.state.value = RecorderState.Idle
            runCurrent()
        }
        assertTrue(R.string.media_storage_full in said)
    }

    @Test
    fun aRefusedStartIsSaid() = runTest {
        val controller = controller()
        for (result in listOf(StartResult.NoMicrophone, StartResult.Busy, StartResult.StorageFull)) {
            recorder.starts = result
            hold(controller, HoldEvent.Down, HoldEvent.Released)
        }
        val cant = R.string.voice_cant_record
        assertEquals(listOf(cant, cant, R.string.media_storage_full), said)
        assertEquals("nothing is felt, nothing sent", 0 to 0, felt.size to notes.sent.size)
    }

    @Test
    fun theFirstHoldAsksForTheMicrophone() = runTest {
        val controller = controller()
        controller.onHold(HoldEvent.Down, permission = false)
        controller.onHold(HoldEvent.Released, permission = true)
        controller.onRefused(forGood = true)
        runCurrent()
        assertEquals(listOf(VoiceEffect.AskPermission, VoiceEffect.Say(R.string.voice_allow_mic, true)), effects)
        assertEquals(emptyList<String>(), recorder.calls)
    }

    @Test
    fun keepingGoesOnRecording() = runTest {
        val controller = controller()
        assertFalse("nothing to ask about", controller.onLeave())
        hold(controller, HoldEvent.Down, HoldEvent.Locked)
        assertTrue(controller.onLeave())
        runCurrent()
        assertFalse("silent while it is asked", (controller.recording.value as RecordingUi.Panel).recording)
        controller.onAnswer(discard = false)
        runCurrent()
        assertTrue((controller.recording.value as RecordingUi.Panel).recording)
        assertNull(controller.question.value)
    }

    @Test
    fun keepingAPausedOneStaysPaused() = runTest {
        val controller = controller()
        hold(controller, HoldEvent.Down, HoldEvent.Locked)
        controller.onPanel(PanelAction.Pause)
        runCurrent()
        controller.onLeave()
        controller.onAnswer(discard = false)
        runCurrent()
        assertFalse((controller.recording.value as RecordingUi.Panel).recording)
    }

    @Test
    fun discardingLeaves() = runTest {
        val controller = controller()
        hold(controller, HoldEvent.Down, HoldEvent.Locked)
        controller.onLeave()
        controller.onAnswer(discard = true)
        runCurrent()
        assertEquals(RecordingUi.None to VoiceEffect.Leave, controller.recording.value to effects.last())
    }

    /** AC-15: a notification for another chat waits for the answer, and "Keep recording" drops it. */
    @Test
    fun aRequestWaitsForTheAnswer() = runTest {
        val controller = controller()
        val other = MessageRef(ChatId("other"), "m")
        hold(controller, HoldEvent.Down, HoldEvent.Locked)
        requests.ask(other)
        runCurrent()
        assertEquals(Question(goesOn = true, leaves = false), controller.question.value)
        controller.onAnswer(discard = false)
        assertNull(requests.asked.value)
        requests.ask(other)
        runCurrent()
        controller.onAnswer(discard = true)
        runCurrent()
        assertEquals("the shell goes on to it", other, requests.asked.value)
        assertTrue("and not back", VoiceEffect.Leave !in effects)
    }

    @Test
    fun anotherChatsRecordingIsNeverSentHere() = runTest {
        recorder.start(ChatId("other"), null)
        recorder.starts = StartResult.Busy
        val controller = controller()
        assertEquals(RecordingUi.None to false, controller.recording.value to controller.active)
        hold(controller, HoldEvent.Down, HoldEvent.Released)
        controller.onNotWritable()
        runCurrent()
        assertEquals(0, notes.sent.size)
        assertTrue("discard" !in recorder.calls)
    }

    /** The screen is made again, or the chat is opened with one there: nobody holds it. */
    @Test
    fun oneThatIsThereShowsThePanel() = runTest {
        recorder.start(chat, null)
        val controller = controller()
        assertTrue(controller.recording.value is RecordingUi.Panel)
        controller.pause()
        runCurrent()
        assertFalse((controller.recording.value as RecordingUi.Panel).recording)
        controller.onCleared()
        assertEquals(listOf(chat), notes.left)
    }

    @Test
    fun refusedForGoodOnlyWhenThePhoneAsksNoMore() {
        assertFalse("closed without an answer", refusedForGood(reasonBefore = false, refusals = 1))
        assertTrue("refused again after a reason", refusedForGood(reasonBefore = true, refusals = 1))
        assertTrue(refusedForGood(reasonBefore = false, refusals = 2))
    }

    /** AC-23. */
    @Test
    fun nothingOfItIsInALog() {
        val panel = RecordingUi.Panel(1, listOf(0.123f), recording = true, canResume = true, preview = null)
        assertFalse("0.123" in panel.toString())
    }
}
