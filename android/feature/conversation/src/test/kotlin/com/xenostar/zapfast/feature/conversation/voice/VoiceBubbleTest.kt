package com.xenostar.zapfast.feature.conversation.voice

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.data.voice.VoicePlayback
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme
import com.xenostar.zapfast.core.model.Attachment
import com.xenostar.zapfast.core.model.ChatMessage
import com.xenostar.zapfast.core.model.DownloadFailure
import com.xenostar.zapfast.core.model.DownloadState
import com.xenostar.zapfast.core.model.MediaKind
import com.xenostar.zapfast.core.model.MessageContent
import com.xenostar.zapfast.core.model.VoiceFacts
import com.xenostar.zapfast.core.model.VoiceSpeed
import com.xenostar.zapfast.core.samples.SampleConversations
import com.xenostar.zapfast.feature.conversation.MediaUi
import com.xenostar.zapfast.feature.conversation.SampleConversationScreen
import com.xenostar.zapfast.feature.conversation.mayaState
import com.xenostar.zapfast.feature.conversation.sampleItems
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** AC-1, AC-2, AC-6 and AC-22 (spec 029): a voice note in the real conversation. */
@RunWith(AndroidJUnit4::class)
class VoiceBubbleTest {
    @get:Rule
    val rule = createComposeRule()

    private val playback = MutableStateFlow<VoicePlayback?>(null)
    private val done = mutableListOf<String>()
    private val composed = HashMap<String, Int>()
    private var media by mutableStateOf(MediaUi())
    private var messages by mutableStateOf(listOf(sound("a"), sound("b")))
    private val voice = VoiceUi(
        playback,
        MutableStateFlow(VoiceSpeed.OneAndHalf),
        onButton = { done += "button ${it.id}" },
        onSeek = { message, to -> done += "seek ${message.id} ${(to * 10).toInt()}" },
        onStep = { message, by -> done += "step ${message.id} $by" },
        onSpeed = { done += "speed" },
        onComposed = { composed.merge(it, 1, Int::plus) }
    )

    private fun sound(
        id: String,
        path: String? = "/$id",
        played: Boolean = false,
        kind: MediaKind = MediaKind.Voice
    ): ChatMessage = SampleConversations.mayaMessages[0].copy(
        id = id,
        fromMe = false,
        content = MessageContent.Media(
            kind,
            Attachment("audio/ogg", 2_400_000, null, null, 42, null, null, path, null),
            null,
            VoiceFacts(ByteArray(64) { 50 }, played).takeIf { kind == MediaKind.Voice }
        )
    )

    private fun show() = rule.setContent {
        ZapTheme {
            val conversation = SampleConversations.mayaConversation.copy(messages = messages)
            SampleConversationScreen(
                mayaState.copy(items = sampleItems(conversation, false)),
                media = media,
                voice = voice
            )
        }
    }

    private fun bubble(words: String): SemanticsNodeInteraction =
        rule.onNodeWithContentDescription(words, substring = true)

    private fun play(id: String, positionMs: Long, playing: Boolean = true) {
        playback.value = VoicePlayback(
            messages[0].chat,
            id,
            MediaKind.Voice,
            playing,
            positionMs,
            42_000,
            VoiceSpeed.Normal,
            false
        )
        rule.waitForIdle()
    }

    private fun action(words: String): String? =
        bubble(words).fetchSemanticsNode().config[SemanticsActions.OnClick].label

    private fun others(words: String): List<String> =
        bubble(words).fetchSemanticsNode().config.getOrNull(SemanticsActions.CustomActions).orEmpty().map { it.label }

    @Test
    fun theWordsAndActions() {
        messages = listOf(sound("a"))
        show()
        val words = "Voice message, 42 seconds"
        bubble("$words, not played, ").assertExists()
        assertEquals("play", action(words))
        assertTrue("Speed, 1.5×" in others(words))
        assertTrue("nothing to move yet", others(words).none { it.contains("5 seconds") })
        play("a", 3_000)
        assertEquals("pause", action(words))
        val steps = bubble(words).fetchSemanticsNode().config[SemanticsActions.CustomActions]
        for (label in listOf("Forward 5 seconds", "Back 5 seconds", "Speed, 1.5×")) {
            rule.runOnUiThread { steps.single { it.label == label }.action() }
        }
        // TalkBack's double tap; a finger there would touch the bars.
        bubble(words).performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(listOf("step a 5000", "step a -5000", "speed", "button a"), done)
    }

    @Test
    fun eachStateIsRead() {
        messages = listOf(sound("a", path = null, played = true))
        show()
        val words = "Voice message, 42 seconds"
        bubble("$words, Not downloaded, 2.4 MB").assertExists()
        assertEquals("download", action(words))
        media = MediaUi(downloads = mapOf("a" to DownloadState.Running(40)))
        rule.waitForIdle()
        bubble("$words, Downloading, 40 percent").assertExists()
        assertEquals("cancel", action(words))
        media = MediaUi(downloads = mapOf("a" to DownloadState.Failed(DownloadFailure.Unavailable)))
        rule.waitForIdle()
        bubble("$words, No longer available").assertExists()
        assertEquals("retry", action(words))
        messages = listOf(sound("a", kind = MediaKind.Audio))
        media = MediaUi()
        rule.waitForIdle()
        bubble("Audio, 42 seconds, ").assertExists()
        assertTrue(others("Audio").none { it.startsWith("Speed") })
    }

    /** By touch: the button at its start, then the bars. */
    @Test
    fun aTapAndADropSeek() {
        messages = listOf(sound("a"))
        show()
        val words = "Voice message, 42 seconds"
        fun x(dp: Int) = dp * rule.density.density
        bubble(words).performTouchInput {
            down(Offset(x(30), centerY))
            up()
        }
        rule.waitForIdle()
        bubble(words).performTouchInput {
            down(Offset(x(90), x(20)))
            repeat(8) { moveBy(Offset(x(8), 0f)) }
            up()
        }
        rule.waitForIdle()
        assertEquals("button a", done.first())
        assertTrue("$done", done.size == 2 && done.last().startsWith("seek a "))
    }

    /** Twenty times a second: only the one that plays, and that once a second. */
    @Test
    fun onlyThePlayingOneRedraws() {
        show()
        play("a", 1_000)
        rule.mainClock.autoAdvance = false
        val before = rule.runOnIdle { composed.toMap() }
        for (ms in 1_050L..1_950L step 50) play("a", ms)
        assertEquals("within a second nothing is composed", before, rule.runOnIdle { composed.toMap() })
        play("a", 2_000)
        rule.mainClock.advanceTimeByFrame()
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        val after = rule.runOnIdle { composed.toMap() }
        assertEquals("the other one never", before["b"], after["b"])
        assertTrue(after.getValue("a") > before.getValue("a"))
    }
}
