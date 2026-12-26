package com.xenostar.zapfast.feature.conversation.voice

import com.xenostar.zapfast.core.data.voice.AppSound
import com.xenostar.zapfast.core.data.voice.Playable
import com.xenostar.zapfast.core.data.voice.SoundOwner
import com.xenostar.zapfast.core.model.Attachment
import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.ChatKind
import com.xenostar.zapfast.core.model.ChatMessage
import com.xenostar.zapfast.core.model.ChatSummary
import com.xenostar.zapfast.core.model.DownloadState
import com.xenostar.zapfast.core.model.MediaKey
import com.xenostar.zapfast.core.model.MediaKind
import com.xenostar.zapfast.core.model.MessageContent
import com.xenostar.zapfast.core.model.PendingUpload
import com.xenostar.zapfast.core.model.Receipt
import com.xenostar.zapfast.core.model.UploadId
import com.xenostar.zapfast.core.model.UploadKind
import com.xenostar.zapfast.core.model.UploadMedia
import com.xenostar.zapfast.core.model.UploadState
import com.xenostar.zapfast.core.model.VoiceDraftId
import com.xenostar.zapfast.core.model.VoiceFacts
import com.xenostar.zapfast.core.model.VoiceSpeed
import com.xenostar.zapfast.core.testing.FakeChatRepository
import com.xenostar.zapfast.core.testing.FakeMediaRepository
import com.xenostar.zapfast.core.testing.FakeVoicePlayer
import com.xenostar.zapfast.feature.conversation.R
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/** AC-2, AC-3, AC-6 and AC-17 (spec 029): what taps on sounds do. */
class SoundsControllerTest {
    private val chat = ChatId("chat")
    private val player = FakeVoicePlayer()
    private val media = FakeMediaRepository()
    private val sound = AppSound()
    private val summary = ChatSummary(chat, "Ann", ChatKind.Direct, 0, 0, false, null, null, false, null)
    private val chats = FakeChatRepository(listOf(summary))
    private var connected = true
    private val said = mutableListOf<Int>()

    private fun TestScope.ui(): VoiceUi {
        val parts = voiceParts(player = player, media = media, sound = sound, chats = chats)
        val sounds = SoundsController(chat, backgroundScope, parts) { connected }
        backgroundScope.launch { sounds.notices.collect { said += it } }
        runCurrent()
        return sounds.ui
    }

    private fun note(id: String, path: String? = "/$id", kind: MediaKind = MediaKind.Voice) = ChatMessage(
        id,
        chat,
        "ann",
        null,
        false,
        1,
        MessageContent.Media(
            kind,
            Attachment("audio/ogg", 1, null, null, 10, null, null, path, null),
            null,
            VoiceFacts(ByteArray(0), played = false).takeIf { kind == MediaKind.Voice }
        ),
        Receipt.None
    )

    private val heard: List<String> get() = player.played.map { it.first.messageId }

    @Test
    fun theButtonPlaysAndPauses() = runTest {
        val ui = ui()
        ui.onButton(note("a"))
        val (played, from) = player.played.single()
        assertEquals(listOf("ann", 10_000L, false, null), listOf(played.sender, played.durationMs, played.played, from))
        ui.onButton(note("a"))
        assertFalse(player.state.value!!.playing)
        ui.onButton(note("a"))
        assertEquals(2, player.played.size)
    }

    @Test
    fun aTapAndADropSeek() = runTest {
        val ui = ui()
        ui.onSeek(note("a"), 0.3f)
        assertEquals("a new one starts there", 3_000L, player.played.single().second)
        ui.onSeek(note("a"), 0.5f)
        assertEquals(5_000L to 1, player.state.value!!.positionMs to player.played.size)
        ui.onStep(note("a"), 20_000)
        assertEquals("not past its end", 10_000L, player.state.value!!.positionMs)
        ui.onStep(note("b"), 5_000)
        assertEquals("only the one that plays", 10_000L, player.state.value!!.positionMs)
    }

    @Test
    fun aTapFetchesThenPlays() = runTest {
        val file = CompletableDeferred<String?>()
        media.fetched = { _, _ -> file.await() }
        val ui = ui()
        ui.onButton(note("a", path = null))
        runCurrent()
        assertEquals(listOf(MediaKey(chat, "a") to false), media.fetches)
        file.complete("/a")
        runCurrent()
        assertEquals("/a", player.played.single().first.path)
    }

    @Test
    fun anotherTapMeanwhileWins() = runTest {
        val file = CompletableDeferred<String?>()
        media.fetched = { _, _ -> file.await() }
        val ui = ui()
        ui.onButton(note("a", path = null))
        runCurrent()
        ui.onButton(note("b"))
        file.complete("/a")
        runCurrent()
        assertEquals(listOf("b"), heard)
    }

    /** A recording begun, or a video, while it was on its way. */
    @Test
    fun anotherSoundMeanwhileWins() = runTest {
        val file = CompletableDeferred<String?>()
        media.fetched = { _, _ -> file.await() }
        val ui = ui()
        ui.onButton(note("a", path = null))
        runCurrent()
        sound.claim(SoundOwner.Recording)
        file.complete("/a")
        runCurrent()
        assertEquals(emptyList<String>(), heard)
    }

    @Test
    fun aTapCancelsADownload() = runTest {
        val key = MediaKey(chat, "a")
        media.states.value = mapOf(key to DownloadState.Running(40))
        ui().onButton(note("a", path = null))
        assertEquals(listOf(key) to 0, media.cancels to media.fetches.size)
    }

    @Test
    fun offlineSaysSo() = runTest {
        connected = false
        ui().onButton(note("a", path = null))
        runCurrent()
        assertEquals(listOf(R.string.media_not_connected), said)
    }

    /** AC-3: shown before the core has answered, and the chat's own from then on. */
    @Test
    fun theSpeedShowsAtOnce() = runTest {
        val ui = ui()
        assertEquals(VoiceSpeed.Normal, ui.speed.value)
        ui.onSpeed()
        runCurrent()
        assertEquals(VoiceSpeed.OneAndHalf to listOf(chat to VoiceSpeed.OneAndHalf), ui.speed.value to player.speeds)
        chats.chats.value = listOf(summary.copy(voiceSpeed = VoiceSpeed.OneAndHalf))
        runCurrent()
        chats.chats.value = listOf(summary.copy(voiceSpeed = VoiceSpeed.Twice))
        runCurrent()
        assertEquals(VoiceSpeed.Twice, ui.speed.value)
    }

    @Test
    fun anUnsentNoteIsHeardFromWhereItIsTapped() = runTest {
        val upload = PendingUpload(
            UploadId("one"),
            chat,
            UploadKind.Voice,
            UploadMedia("audio/ogg", 1, null, null, null, 10, null),
            null,
            replies = false,
            viewOnce = false,
            hd = false,
            UploadState.Waiting,
            0,
            VoiceFacts(ByteArray(64), played = false),
            VoiceDraftId("draft")
        )
        val ui = ui()
        ui.onUpload(upload, 0.5f)
        val (played, from) = player.played.single()
        assertEquals(Playable.idOf(upload.id) to 5_000L, played.messageId to from)
        assertEquals("nobody is told", true to true, played.played to played.fromMe)
        ui.onUpload(upload, 0.1f)
        assertFalse(player.state.value!!.playing)
    }

    @Test
    fun aDamagedFileIsSaidInItsOwnChat() = runTest {
        ui()
        player.failures.tryEmit(MediaKey(ChatId("other"), "x"))
        player.failures.tryEmit(MediaKey(chat, "a"))
        runCurrent()
        assertEquals(listOf(R.string.voice_cant_play), said)
    }
}
