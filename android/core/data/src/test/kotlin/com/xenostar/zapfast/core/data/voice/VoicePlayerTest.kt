package com.xenostar.zapfast.core.data.voice

import com.xenostar.zapfast.core.data.Conversation
import com.xenostar.zapfast.core.data.VisibleChat
import com.xenostar.zapfast.core.data.media.MediaGone
import com.xenostar.zapfast.core.model.Attachment
import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.ChatKind
import com.xenostar.zapfast.core.model.ChatMessage
import com.xenostar.zapfast.core.model.ChatSummary
import com.xenostar.zapfast.core.model.CoreState
import com.xenostar.zapfast.core.model.LinkStatus
import com.xenostar.zapfast.core.model.MediaKey
import com.xenostar.zapfast.core.model.MediaKind
import com.xenostar.zapfast.core.model.MessageContent
import com.xenostar.zapfast.core.model.PendingUpload
import com.xenostar.zapfast.core.model.Receipt
import com.xenostar.zapfast.core.model.UploadId
import com.xenostar.zapfast.core.model.UploadKind
import com.xenostar.zapfast.core.model.UploadMedia
import com.xenostar.zapfast.core.model.UploadState
import com.xenostar.zapfast.core.model.VoiceFacts
import com.xenostar.zapfast.core.model.VoiceSpeed
import com.xenostar.zapfast.core.testing.FakeChatRepository
import com.xenostar.zapfast.core.testing.FakeConversationRepository
import com.xenostar.zapfast.core.testing.FakeCoreBridge
import com.xenostar.zapfast.core.testing.FakeMediaRepository
import com.xenostar.zapfast.core.testing.FakeUploadRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** AC-2 to AC-5, AC-9 and AC-19 (spec 029): what plays, what follows it, and who else may sound. */
class VoicePlayerTest {
    private val chat = ChatId("chat")
    private val bridge = FakeCoreBridge().apply { state.value = CoreState.Running(LinkStatus.Connected) }
    private val out = FakeAudioOut()
    private val focus = FakeSoundFocus()
    private val ear = FakeEar()
    private val sound = AppSound()
    private val conversations = FakeConversationRepository()
    private val chats = FakeChatRepository()
    private val media = FakeMediaRepository()
    private val visible = VisibleChat().also { it.show(chat) }
    private val foreground = FakeForeground()
    private val uploads = FakeUploadRepository()
    private val missing = mutableSetOf<String>()

    private fun TestScope.player(): DefaultVoicePlayer {
        val dispatcher = StandardTestDispatcher(testScheduler)
        out.later = { backgroundScope.launch(dispatcher) { it() } }
        return DefaultVoicePlayer(
            out, focus, ear, sound, VoiceRun(conversations), chats, media, visible, foreground, bridge,
            uploads,
            dispatcher,
            backgroundScope, dispatcher
        ).also {
            it.fileExists = { path -> path !in missing }
            runCurrent()
        }
    }

    @Suppress("LongParameterList") // What a run looks at.
    private fun note(
        id: String,
        played: Boolean = false,
        fromMe: Boolean = false,
        path: String? = "/$id",
        sender: String = "ann",
        kind: MediaKind = MediaKind.Voice
    ) = ChatMessage(
        id,
        chat,
        sender,
        null,
        fromMe,
        1L,
        MessageContent.Media(
            kind,
            Attachment("audio/ogg", 1L, null, null, 5, null, null, path, null),
            null,
            VoiceFacts(ByteArray(0), played).takeIf { kind == MediaKind.Voice }
        ),
        Receipt.None
    )

    private fun text(id: String) = ChatMessage(id, chat, "ann", null, false, 1L, MessageContent.Deleted, Receipt.None)

    private fun window(vararg messages: ChatMessage) {
        conversations.window(chat).value = Conversation(messages.toList(), loaded = true)
    }

    private fun playable(message: ChatMessage): Playable {
        val content = message.content as MessageContent.Media
        return Playable(
            chat,
            message.id,
            message.sender,
            content.kind,
            content.attachment.path!!,
            5_000,
            content.voice?.played ?: true,
            message.fromMe
        )
    }

    private fun TestScope.play(player: VoicePlayer, message: ChatMessage, fromMs: Long? = null) {
        player.play(playable(message), fromMs)
        runCurrent()
    }

    private fun TestScope.finish() {
        out.finish()
        runCurrent()
    }

    private val heard: List<String> get() = out.loaded.map { it.messageId }

    @Test
    fun itPlaysPausesAndSeeks() = runTest {
        val player = player()
        play(player, note("a"), fromMs = 2_000)
        assertEquals(true to 2_000L, player.state.value!!.let { it.playing to it.positionMs })
        assertTrue(focus.held && ear.listening)
        player.pause()
        runCurrent()
        assertFalse("other apps may go on", player.state.value!!.playing || focus.held || ear.listening)
        player.seekTo(3_000)
        play(player, note("a"))
        assertEquals(true to 3_000L, player.state.value!!.let { it.playing to it.positionMs })
        assertEquals("the same one goes on", listOf("a"), heard)
        finish()
        assertNull(player.state.value)
        assertNull(sound.owner.value)
        assertFalse(focus.held)
    }

    @Test
    fun marksAnUnplayedNoteOnce() = runTest {
        val player = player()
        for (message in listOf(note("a"), note("b", played = true), note("c", fromMe = true))) play(player, message)
        play(player, note("d", kind = MediaKind.Audio))
        assertEquals(listOf(Triple(chat, "a", "ann")), bridge.played)
    }

    @Test
    fun theRunPlaysWhatIsUnplayedUpToAnythingElse() = runTest {
        window(
            note("a"),
            note("b", played = true),
            note("mine", fromMe = true),
            note("c", sender = "ben"),
            text("t"),
            note("d")
        )
        val player = player()
        play(player, note("a"))
        assertEquals("ready before it is needed", "c", out.next?.messageId)
        finish()
        assertEquals("c", player.state.value?.messageId)
        assertEquals(listOf("ann", "ben"), bridge.played.map { it.third })
        finish()
        assertNull(player.state.value)
        assertEquals(listOf("a", "c"), heard)
        assertEquals("the chat was held once, and not read", listOf("open", "close"), conversations.calls)
    }

    @Test
    fun anAudioFileIsNoPartOfARun() = runTest {
        window(note("a"), note("song", kind = MediaKind.Audio), note("b"))
        val player = player()
        play(player, note("a"))
        assertNull(out.next)
        play(player, note("song", kind = MediaKind.Audio))
        assertFalse("nor for the ear", ear.listening)
        finish()
        assertNull(player.state.value)
    }

    @Test
    fun aNoteNotHereIsFetchedAndWaitedFor() = runTest {
        window(note("a"), note("b", path = null))
        val file = CompletableDeferred<String?>()
        media.fetched = { _, _ -> file.await() }
        val player = player()
        play(player, note("a"))
        assertEquals(listOf(MediaKey(chat, "b") to false), media.fetches)
        assertTrue(out.holds)
        finish()
        assertEquals("it waits", "a", player.state.value?.messageId)
        file.complete("/b")
        runCurrent()
        assertEquals("b" to true, player.state.value!!.let { it.messageId to it.playing })
        assertEquals(listOf("a", "b"), bridge.played.map { it.second })
    }

    /** Roaming, Data Saver, or gone from the phone: the run ends. */
    @Test
    fun aNoteThatCannotBeHadEndsTheRun() = runTest {
        window(note("a"), note("b", path = null))
        visible.hide(chat)
        val player = player()
        play(player, note("a"))
        assertEquals("nobody sees the chat", listOf(MediaKey(chat, "b") to true), media.fetches)
        assertFalse(out.holds)
        finish()
        assertNull(player.state.value)
    }

    @Test
    fun deletedWhileItPlaysTheRunGoesOn() = runTest {
        window(note("a"), note("b"))
        val player = player()
        play(player, note("a"))
        media.gone.tryEmit(MediaGone.Message(MediaKey(chat, "a")))
        runCurrent()
        assertEquals("b" to true, player.state.value?.let { it.messageId to it.playing })
        media.gone.tryEmit(MediaGone.Message(MediaKey(chat, "b")))
        runCurrent()
        assertNull(player.state.value)
    }

    @Test
    fun theNextOneDeletedIsNotPlayed() = runTest {
        window(note("a"), note("b"), note("c"))
        val player = player()
        play(player, note("a"))
        window(note("a"), note("c"))
        runCurrent()
        assertEquals("c", out.next?.messageId)
    }

    @Test
    fun anotherAppsSoundPausesItForGood() = runTest {
        val player = player()
        play(player, note("a"))
        focus.losses.tryEmit(Unit)
        runCurrent()
        assertFalse(player.state.value!!.playing || focus.held)
        focus.given = false
        play(player, note("a"))
        assertFalse("during a call", player.state.value!!.playing)
        play(player, note("b"))
        assertEquals("a", player.state.value!!.messageId)
    }

    @Test
    fun anotherSoundOfZapFastsStopsIt() = runTest {
        val player = player()
        play(player, note("a"))
        sound.claim(SoundOwner.Recording)
        runCurrent()
        assertNull(player.state.value)
        assertEquals("not taken from it", SoundOwner.Recording, sound.owner.value)
    }

    /** The notification's and a headset's buttons work the player itself. */
    @Test
    fun buttonsOutsideZapFastWork() = runTest {
        val player = player()
        play(player, note("a"))
        out.pause()
        runCurrent()
        assertFalse(player.state.value!!.playing || focus.held)
        out.play()
        runCurrent()
        assertTrue(player.state.value!!.playing && focus.held)
        out.stop()
        runCurrent()
        assertNull(player.state.value)
        assertFalse(focus.held)
    }

    @Test
    fun theSpeedIsTheChats() = runTest {
        chats.chats.value = listOf(
            ChatSummary(chat, "Ann", ChatKind.Direct, 0, 0, false, null, null, false, null)
                .copy(voiceSpeed = VoiceSpeed.Twice)
        )
        val player = player()
        play(player, note("a"))
        assertEquals(2f, out.factor)
        assertEquals("Ann" to "A", out.loaded.last().let { it.title to it.initials })
        player.setSpeed(chat, VoiceSpeed.OneAndHalf)
        assertEquals(1.5f, out.factor)
        assertEquals(listOf(chat to VoiceSpeed.OneAndHalf), bridge.speeds)
        play(player, note("song", kind = MediaKind.Audio))
        player.setSpeed(chat, VoiceSpeed.Twice)
        assertEquals("audio files have none", 1f, out.factor)
    }

    @Test
    fun unlinkingStopsIt() = runTest {
        val player = player()
        play(player, note("a"))
        bridge.state.value = CoreState.Running(LinkStatus.LoggedOut)
        runCurrent()
        assertNull(player.state.value)
    }

    /** The one before has ended, and the player says so until the new one is heard of. */
    @Test
    fun aRunNeverSkipsANote() = runTest {
        out.slowLoads = true
        window(note("a"), note("b", path = null), note("c"))
        val file = CompletableDeferred<String?>()
        media.fetched = { _, _ -> file.await() }
        val player = player()
        play(player, note("a"))
        finish()
        file.complete("/b")
        runCurrent()
        assertEquals("b" to true, player.state.value!!.let { it.messageId to it.playing })
        assertEquals(listOf("a", "b"), heard)
        assertEquals("nor marks one that was not heard", listOf("a", "b"), bridge.played.map { it.second })
        assertEquals("c", out.next?.messageId)
    }

    @Test
    fun deletedWhileTheNextIsFetchedTheRunGoesOn() = runTest {
        window(note("a"), note("b", path = null))
        val file = CompletableDeferred<String?>()
        media.fetched = { _, _ -> file.await() }
        val player = player()
        play(player, note("a"))
        media.gone.tryEmit(MediaGone.Message(MediaKey(chat, "a")))
        runCurrent()
        assertFalse("silent at once", player.state.value!!.playing)
        player.resume()
        runCurrent()
        assertFalse("and for good", player.state.value!!.playing)
        out.play()
        runCurrent()
        assertFalse("from the notification too", player.state.value!!.playing)
        file.complete("/b")
        runCurrent()
        assertEquals("b" to true, player.state.value!!.let { it.messageId to it.playing })
    }

    /** It was told to wait at its end, and the next one came in that very moment. */
    @Test
    fun theNextOneIsPlayedAlsoWhenItCameLate() = runTest {
        window(note("a"), note("b"))
        val player = player()
        play(player, note("a"))
        out.holds = true
        finish()
        assertEquals("b" to true, player.state.value!!.let { it.messageId to it.playing })
    }

    /** AC-4: the sender hears of it once there is sound, not when the file turns out to be gone. */
    @Test
    fun aMissingFileIsFetchedBeforeItIsMarked() = runTest {
        missing += "/a"
        val file = CompletableDeferred<String?>()
        media.fetched = { _, _ -> file.await() }
        val player = player()
        play(player, note("a"))
        assertEquals(listOf(MediaKey(chat, "a") to "/a"), media.missing)
        assertEquals(0 to null, bridge.played.size to player.state.value)
        file.complete("/new")
        runCurrent()
        assertEquals(1 to "a", bridge.played.size to player.state.value?.messageId)
    }

    @Test
    fun anotherTapMeanwhileWins() = runTest {
        missing += "/a"
        val file = CompletableDeferred<String?>()
        media.fetched = { _, _ -> file.await() }
        val player = player()
        play(player, note("a"))
        play(player, note("b"))
        file.complete("/new")
        runCurrent()
        assertEquals(listOf("b"), heard)
    }

    @Test
    fun aDamagedFileIsSaid() = runTest {
        val player = player()
        val said = mutableListOf<MediaKey>()
        backgroundScope.launch { player.failures.collect { said += it } }
        play(player, note("a"))
        out.errors.tryEmit(out.loaded.last())
        out.stop()
        runCurrent()
        assertEquals(listOf(MediaKey(chat, "a")) to null, said to player.state.value)
    }

    @Test
    fun anotherChatStopsIt() = runTest {
        val player = player()
        play(player, note("a"))
        visible.hide(chat)
        runCurrent()
        assertTrue("on the tabs it plays on", player.state.value!!.playing)
        visible.show(ChatId("other"))
        runCurrent()
        assertNull(player.state.value)
    }

    /** AC-3: the chip works on a note that does not play, and the next play goes by it. */
    @Test
    fun theSpeedIsKeptWithNothingPlaying() = runTest {
        val summary = ChatSummary(chat, "Ann", ChatKind.Direct, 0, 0, false, null, null, false, null)
        chats.chats.value = listOf(summary)
        val player = player()
        player.setSpeed(chat, VoiceSpeed.Twice)
        assertEquals(listOf(chat to VoiceSpeed.Twice), bridge.speeds)
        play(player, note("a"))
        assertEquals(2f, out.factor)
        chats.chats.value = listOf(summary.copy(voiceSpeed = VoiceSpeed.Twice))
        runCurrent()
        chats.chats.value = listOf(summary)
        play(player, note("b"))
        assertEquals("the chat's own again", 1f, out.factor)
    }

    /** P2-5: an own note is heard before it is sent, until it is. */
    @Test
    fun anUploadStopsWhenItIsSent() = runTest {
        val id = UploadId("one")
        fun upload(state: UploadState) = PendingUpload(
            id,
            chat,
            UploadKind.Voice,
            UploadMedia("audio/ogg", 1, null, null, null, 5, null),
            null,
            replies = false,
            viewOnce = false,
            hd = false,
            state,
            0
        )
        uploads.uploads.value = listOf(upload(UploadState.Uploading(null)))
        val player = player()
        play(player, note(Playable.idOf(id), fromMe = true, played = true))
        assertTrue(player.state.value!!.playing)
        uploads.uploads.value = listOf(upload(UploadState.Sending("m")))
        runCurrent()
        assertNull(player.state.value)
        assertEquals("the core knows no such message", emptyList<Any>(), media.missing + bridge.played)
    }
}
