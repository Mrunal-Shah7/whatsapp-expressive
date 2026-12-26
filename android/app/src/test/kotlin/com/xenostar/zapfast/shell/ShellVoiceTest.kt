package com.xenostar.zapfast.shell

import com.xenostar.zapfast.core.data.voice.OpenRequests
import com.xenostar.zapfast.core.data.voice.RecorderState
import com.xenostar.zapfast.core.data.voice.VoicePlayback
import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.MediaKind
import com.xenostar.zapfast.core.model.MessageRef
import com.xenostar.zapfast.core.model.VoiceSpeed
import com.xenostar.zapfast.core.samples.SampleConversations
import com.xenostar.zapfast.core.testing.FakeChatRepository
import com.xenostar.zapfast.core.testing.FakeVoicePlayer
import com.xenostar.zapfast.core.testing.FakeVoiceRecorder
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** AC-8, AC-9 and AC-15 (spec 029): where a request leads, and what the card's buttons do. */
class ShellVoiceTest {
    private val maya = SampleConversations.maya
    private val crew = SampleConversations.hikingCrew
    private val player = FakeVoicePlayer()
    private val requests = OpenRequests()
    private val recorder = FakeVoiceRecorder()
    private val chats = FakeChatRepository()
    private val openings = mutableListOf<Opening>()

    private fun TestScope.voice(): ShellVoice {
        val voice = ShellVoiceViewModel(player, requests, recorder, chats).voice
        backgroundScope.launch { voice.openings.collect { openings += it } }
        runCurrent()
        return voice
    }

    @Test
    fun aRequestWaitsForTheChats() = runTest {
        voice()
        requests.ask(MessageRef(maya.id, "m"))
        runCurrent()
        assertEquals("a cold start", emptyList<Opening>(), openings)
        chats.chats.value = listOf(maya)
        runCurrent()
        assertEquals(listOf<Opening>(Opening.Open(maya.id)), openings)
        requests.take(maya.id)
        runCurrent()
        requests.ask(MessageRef(maya.id, "m"))
        runCurrent()
        assertEquals("the same one again", 2, openings.size)
    }

    @Test
    fun anUnknownChatIsIgnored() = runTest {
        chats.chats.value = listOf(maya)
        voice()
        requests.ask(MessageRef(ChatId("stranger"), "m"))
        runCurrent()
        assertEquals(emptyList<Opening>(), openings)
        assertNull(requests.asked.value)
    }

    /** The chat with the recording asks first; the shell goes on once the recording is gone. */
    @Test
    fun aRecordingElsewhereIsAskedAboutFirst() = runTest {
        chats.chats.value = listOf(maya, crew)
        recorder.start(maya.id, null)
        voice()
        requests.ask(MessageRef(crew.id, "m"))
        runCurrent()
        assertEquals(listOf<Opening>(Opening.ShowQuestion), openings)
        recorder.state.value = RecorderState.Idle
        runCurrent()
        assertEquals(Opening.Open(crew.id), openings.last())
    }

    @Test
    fun theCardsButtons() = runTest {
        val voice = voice()
        player.state.value =
            VoicePlayback(maya.id, "m5", MediaKind.Voice, true, 0, 42_000, VoiceSpeed.Normal, false, "Maya")
        voice.onPlayPause()
        assertEquals(false, player.state.value?.playing)
        voice.onPlayPause()
        assertEquals(true, player.state.value?.playing)
        voice.onOpen()
        assertEquals(MessageRef(maya.id, "m5"), requests.asked.value)
        voice.onClose()
        assertNull(player.state.value)
    }
}
