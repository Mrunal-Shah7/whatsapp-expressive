package com.xenostar.zapfast.core.data.voice

import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.CoreState
import com.xenostar.zapfast.core.model.LinkStatus
import com.xenostar.zapfast.core.testing.FakeCoreBridge
import com.xenostar.zapfast.core.testing.FakeUploadRepository
import java.io.File
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** AC-10, AC-12 and AC-20 (spec 029): what becomes of a recording, whoever is still there to see it. */
class VoiceNotesTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val chat = ChatId("chat")
    private val mic = FakePcmSource()
    private val focus = FakeSoundFocus()
    private val sound = AppSound()
    private val foreground = FakeForeground()
    private val uploads = FakeUploadRepository()

    private fun TestScope.drafts() = DefaultVoiceDrafts(
        File(folder.root, "outgoing"),
        Clock.fixed(Instant.EPOCH, ZoneOffset.UTC),
        StandardTestDispatcher(testScheduler)
    )

    private fun TestScope.recorder() = DefaultVoiceRecorder(
        mic,
        focus,
        sound,
        foreground,
        drafts(),
        FakeCoreBridge().apply { state.value = CoreState.Running(LinkStatus.Connected) },
        backgroundScope,
        StandardTestDispatcher(testScheduler)
    ).also { runCurrent() }

    private suspend fun TestScope.record(recorder: VoiceRecorder, seconds: Double) {
        recorder.start(chat, null)
        mic.speak(seconds)
        runCurrent()
    }

    @Test
    fun aNoteSentWhileLeavingStillGoes() = runTest {
        val recorder = recorder()
        val notes = DefaultVoiceNotes(recorder, uploads, backgroundScope)
        record(recorder, 2.0)
        val screen = backgroundScope.launch { notes.send(chat, "q").await() }
        runCurrent()
        screen.cancel()
        notes.leave(chat, null)
        runCurrent()
        assertEquals(listOf(Triple(chat, 2, "q")), uploads.voices.map { Triple(it.first, it.second.seconds, it.third) })
        assertEquals("sent, so not kept too", 0, uploads.kept.size)
    }

    @Test
    fun leavingKeepsIt() = runTest {
        val recorder = recorder()
        val notes = DefaultVoiceNotes(recorder, uploads, backgroundScope)
        record(recorder, 2.0)
        notes.leave(chat, "q")
        runCurrent()
        assertEquals(listOf("q"), uploads.kept.map { it.third })
        record(recorder, 0.5)
        notes.leave(chat, null)
        runCurrent()
        assertEquals("too short", 1, uploads.kept.size)
        assertEquals(RecorderState.Idle, recorder.state.value)
    }

    @Test
    fun anotherChatsRecordingIsLeftAlone() = runTest {
        val recorder = recorder()
        val notes = DefaultVoiceNotes(recorder, uploads, backgroundScope)
        record(recorder, 2.0)
        val other = ChatId("other")
        assertEquals(SendResult.Nothing, notes.send(other, null).await())
        notes.leave(other, null)
        runCurrent()
        assertTrue(recorder.state.value is RecorderState.Recording)
        assertEquals(0 to 0, uploads.voices.size to uploads.kept.size)
    }

    /** AC-12: heard as often as wanted, and never over something else. */
    @Test
    fun thePreviewGivesWay() = runTest {
        val out = FakePreviewOut()
        val drafts = drafts()
        val preview = DefaultVoicePreview(
            out,
            focus,
            sound,
            drafts,
            foreground,
            backgroundScope,
            StandardTestDispatcher(testScheduler)
        )
        runCurrent()
        val draft = drafts.create(chat, null)
        fun playing(): Boolean? {
            runCurrent()
            return preview.state.value?.playing
        }
        val ways = listOf(
            { focus.losses.tryEmit(Unit) },
            { sound.claim(SoundOwner.Recording) },
            { foreground.started.value = false },
            { out.finish() }
        )
        for (way in ways) {
            foreground.started.value = true
            preview.play(draft)
            assertEquals(true, playing())
            way()
            assertEquals(false, playing())
            assertEquals("other apps may go on", false, focus.held)
        }
        focus.given = false
        preview.play(draft)
        assertEquals("during a call", false, playing())
        preview.stop()
        assertEquals(null, playing())
    }
}
