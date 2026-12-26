package com.xenostar.zapfast.core.data.voice

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.data.VisibleChat
import com.xenostar.zapfast.core.media.voice.WavReader
import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.CoreState
import com.xenostar.zapfast.core.model.LinkStatus
import com.xenostar.zapfast.core.model.MediaKey
import com.xenostar.zapfast.core.model.MediaKind
import com.xenostar.zapfast.core.testing.FakeChatRepository
import com.xenostar.zapfast.core.testing.FakeConversationRepository
import com.xenostar.zapfast.core.testing.FakeCoreBridge
import com.xenostar.zapfast.core.testing.FakeMediaRepository
import com.xenostar.zapfast.core.testing.FakeUploadRepository
import java.io.File
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith

/** AC-10 and AC-12 to AC-14 (spec 029): a recording from the first word until it is sent or gone. */
@RunWith(AndroidJUnit4::class)
class VoiceRecorderTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val bridge = FakeCoreBridge().apply { state.value = CoreState.Running(LinkStatus.Connected) }
    private val mic = FakePcmSource()
    private val focus = FakeSoundFocus()
    private val sound = AppSound()
    private val foreground = FakeForeground()
    private val chat = ChatId("chat")
    private val root by lazy { File(folder.root, "outgoing") }

    private fun TestScope.recorder(): DefaultVoiceRecorder {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val drafts = DefaultVoiceDrafts(root, Clock.fixed(Instant.EPOCH, ZoneOffset.UTC), dispatcher)
        return DefaultVoiceRecorder(mic, focus, sound, foreground, drafts, bridge, backgroundScope, dispatcher)
            .also { runCurrent() }
    }

    private fun TestScope.speak(seconds: Double) {
        mic.speak(seconds)
        runCurrent()
    }

    private val left: List<String> get() = root.list().orEmpty().toList()

    private fun paused(recorder: VoiceRecorder) = recorder.state.value as RecorderState.Paused

    @Test
    fun aRecordingIsKeptToBeSent() = runTest {
        val recorder = recorder()
        val draft = (recorder.start(chat, "q") as StartResult.Started).draft
        speak(3.0)
        val now = recorder.state.value as RecorderState.Recording
        assertEquals(draft to 3_000L, now.draft to now.elapsedMs)
        assertEquals(60, now.recent.size)
        assertEquals(SoundOwner.Recording, sound.owner.value)

        val kept = recorder.stop() as StopResult.Kept
        assertEquals(draft to 3, kept.draft to kept.seconds)
        assertEquals(64, kept.waveform.size)
        assertEquals(RecorderState.Idle, recorder.state.value)
        assertEquals(listOf(draft.value), left)
        assertEquals("the microphone and the sound are given back", 1 to false, mic.closed to focus.held)
        assertNull(sound.owner.value)
    }

    @Test
    fun tooShortIsNotSent() = runTest {
        val recorder = recorder()
        recorder.start(chat, null)
        speak(0.5)
        assertEquals(StopResult.TooShort, recorder.stop())
        assertEquals(emptyList<String>(), left)
        assertEquals(StopResult.Nothing, recorder.stop())
    }

    @Test
    fun resumingAddsToIt() = runTest {
        val recorder = recorder()
        val draft = (recorder.start(chat, null) as StartResult.Started).draft
        speak(1.0)
        recorder.pause()
        assertEquals(1_000L to null, paused(recorder).elapsedMs to paused(recorder).reason)
        assertFalse("other apps may sound meanwhile", focus.held)
        assertTrue(recorder.resume())
        speak(1.0)
        assertEquals(2, (recorder.stop() as StopResult.Kept).seconds)
        assertEquals(96_000L, WavReader.samples(File(root, "${draft.value}/recording.wav")))
    }

    @Test
    fun discardingLeavesNothing() = runTest {
        val recorder = recorder()
        recorder.start(chat, null)
        speak(2.0)
        recorder.discard()
        assertEquals(RecorderState.Idle to emptyList<String>(), recorder.state.value to left)
    }

    @Test
    fun pausesAtFifteenMinutes() = runTest {
        val recorder = recorder()
        recorder.start(chat, null)
        speak(15 * 60 + 5.0)
        assertEquals(900_000L to PauseReason.Cap, paused(recorder).elapsedMs to paused(recorder).reason)
        assertFalse(recorder.resume())
        assertEquals(900, (recorder.stop() as StopResult.Kept).seconds)
    }

    @Test
    fun anInterruptionPausesIt() = runTest {
        val another = SoundOwner.Voice(MediaKey(chat, "m"))
        val ways = listOf<() -> Unit>(
            { focus.losses.tryEmit(Unit) },
            { mic.silenced.value = true },
            { foreground.started.value = false },
            { sound.claim(another) },
            { mic.breakOff() }
        )
        val recorder = recorder()
        for (way in ways) {
            recorder.start(chat, null)
            speak(1.0)
            way()
            runCurrent()
            assertEquals(1_000L to PauseReason.Interrupted, paused(recorder).elapsedMs to paused(recorder).reason)
            assertEquals(mic.opened, mic.closed)
            foreground.started.value = true
            recorder.discard()
        }
    }

    @Test
    fun withoutAMicrophoneNothingStarts() = runTest {
        val recorder = recorder()
        mic.available = false
        assertEquals(StartResult.NoMicrophone, recorder.start(chat, null))
        mic.available = true
        focus.given = false
        assertEquals("during a call", StartResult.NoMicrophone, recorder.start(chat, null))
        assertEquals(Triple(false, null, 0), Triple(focus.held, sound.owner.value, left.size))
        focus.given = true
        assertTrue(recorder.start(chat, null) is StartResult.Started)
        assertEquals("one at a time", StartResult.Busy, recorder.start(chat, null))
    }

    @Test
    fun unlinkingDiscardsIt() = runTest {
        val recorder = recorder()
        recorder.start(chat, null)
        speak(2.0)
        bridge.state.value = CoreState.Running(LinkStatus.LoggedOut)
        runCurrent()
        assertEquals(RecorderState.Idle to emptyList<String>(), recorder.state.value to left)
    }

    /** The owner left while the microphone was opening: nobody holds it, so nothing records. */
    @Test
    fun aRecordingNobodyHoldsIsGone() = runTest {
        val recorder = recorder()
        val asking = backgroundScope.launch(start = CoroutineStart.UNDISPATCHED) { recorder.start(chat, null) }
        asking.cancel()
        runCurrent()
        assertEquals(RecorderState.Idle to emptyList<String>(), recorder.state.value to left)
        assertEquals(1 to 1, mic.opened to mic.closed)
        assertFalse(focus.held)
    }

    /** The screen that asked is gone: the microphone is closed all the same. */
    @Test
    fun aStepIsFinishedWithoutWhoAskedForIt() = runTest {
        val recorder = recorder()
        recorder.start(chat, null)
        speak(2.0)
        val stopping = backgroundScope.launch(start = CoroutineStart.UNDISPATCHED) { recorder.discard() }
        stopping.cancel()
        runCurrent()
        assertEquals(RecorderState.Idle to 1, recorder.state.value to mic.closed)
        assertFalse(focus.held)
    }

    /** A very quick tap: the end comes before the beginning is done, and still after it. */
    @Test
    fun stepsGoInTheOrderTheyWereAskedFor() = runTest {
        val recorder = recorder()
        backgroundScope.launch(start = CoroutineStart.UNDISPATCHED) { recorder.start(chat, null) }
        val stopped = backgroundScope.async(start = CoroutineStart.UNDISPATCHED) { recorder.stop() }
        runCurrent()
        assertEquals(StopResult.TooShort, stopped.await())
        assertEquals(RecorderState.Idle, recorder.state.value)
    }

    /** One focus for both: who stops last must not give away the other's (AC-14, AC-19). */
    @Test
    fun thePlayerAndTheRecorderKeepTheirOwnFocus() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val recorder = recorder()
        val player = DefaultVoicePlayer(
            FakeAudioOut(),
            focus,
            FakeEar(),
            sound,
            VoiceRun(FakeConversationRepository()),
            FakeChatRepository(),
            FakeMediaRepository(),
            VisibleChat(),
            foreground,
            bridge,
            FakeUploadRepository(),
            dispatcher,
            backgroundScope,
            dispatcher
        ).also { it.fileExists = { true } }
        val note = Playable(chat, "m", "ann", MediaKind.Voice, "/m", 1_000, played = true, fromMe = false)
        player.play(note)
        runCurrent()
        recorder.start(chat, null)
        speak(1.0)
        assertNull(player.state.value)
        assertTrue("the recorder's", focus.holder === recorder)
        player.play(note)
        runCurrent()
        assertTrue(recorder.state.value is RecorderState.Paused)
        assertTrue("the player's", focus.holder === player)
        assertTrue(player.state.value!!.playing)
    }
}
