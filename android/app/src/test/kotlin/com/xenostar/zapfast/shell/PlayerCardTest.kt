package com.xenostar.zapfast.shell

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.data.voice.VoicePlayback
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme
import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.MediaKind
import com.xenostar.zapfast.core.model.MessageRef
import com.xenostar.zapfast.core.model.VoiceSpeed
import com.xenostar.zapfast.core.testing.Variant
import com.xenostar.zapfast.core.testing.captureZap
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** AC-8 (spec 029): the card of what plays after its chat was left. */
@RunWith(AndroidJUnit4::class)
class PlayerCardTest {
    @get:Rule
    val rule = createComposeRule()

    private val done = mutableListOf<String>()

    private fun playback(chat: String = "a", playing: Boolean = true, kind: MediaKind = MediaKind.Voice) =
        VoicePlayback(ChatId(chat), "m", kind, playing, 17_000, 42_000, VoiceSpeed.Normal, false, "Lena Fischer")

    private val now = MutableStateFlow<VoicePlayback?>(playback())
    private val openings = MutableSharedFlow<Opening>(extraBufferCapacity = 4)
    private val voice = ShellVoice(
        now,
        openings,
        onPlayPause = { done += "play" },
        onClose = { done += "close" },
        onOpen = { done += "open" }
    )

    private val shell = MainShellViewModel()

    private fun show() = rule.setContent {
        ZapTheme {
            MainShell(
                shell,
                chats = { _, _, _ -> },
                conversation = { _, _, _ -> },
                viewer = { _, _, _ -> },
                info = { _, _ -> },
                pictureInPictureClosed = { emptyFlow() },
                voice = { voice }
            )
        }
    }

    @Test
    fun card() = rule.captureZap("PlayerCard", setOf(Variant.Dark, Variant.Light, Variant.DarkLargeFont)) {
        Column(Modifier.padding(vertical = 12.dp)) {
            PlayerCard(voice, shown = true, barHidden = false)
            Box(Modifier.padding(4.dp))
            PlayerCard(
                ShellVoice(MutableStateFlow(playback("b", playing = false, MediaKind.Audio))),
                shown = true,
                barHidden = false
            )
        }
    }

    @Test
    fun pauseCloseOpen() {
        show()
        rule.onNodeWithText("Lena Fischer").assertIsDisplayed()
        rule.onNodeWithText("Voice message · 0:17 / 0:42").assertIsDisplayed()
        rule.onNodeWithContentDescription("Pause").performClick()
        rule.onNodeWithContentDescription("Close").performClick()
        rule.onNodeWithText("Lena Fischer").performClick()
        assertEquals(listOf("play", "close", "open"), done)
        now.value = null
        rule.waitForIdle()
        rule.onNodeWithText("Lena Fischer").assertDoesNotExist()
    }

    @Test
    fun hiddenOverAChat() {
        show()
        rule.runOnIdle { shell.open(ChatId("a")) }
        rule.waitForIdle()
        rule.onNodeWithText("Lena Fischer").assertDoesNotExist()
        rule.runOnIdle { shell.back() }
        rule.waitForIdle()
        rule.onNodeWithText("Lena Fischer").assertIsDisplayed()
    }

    /** From the card or a notification; and a question is not hidden under what lies over its chat. */
    @Test
    fun aRequestOpensItsChat() {
        show()
        rule.waitForIdle()
        openings.tryEmit(Opening.Open(ChatId("a")))
        rule.waitForIdle()
        assertEquals(listOf(ChatsKey, ConversationKey("a")), shell.stack.toList())
        rule.runOnIdle { shell.openInfo(MessageRef(ChatId("a"), "m")) }
        openings.tryEmit(Opening.ShowQuestion)
        rule.waitForIdle()
        assertEquals(listOf(ChatsKey, ConversationKey("a")), shell.stack.toList())
    }

    @Test
    fun audioSaysAudio() {
        now.value = playback(kind = MediaKind.Audio, playing = false)
        show()
        rule.onNodeWithText("Audio · 0:17 / 0:42").assertIsDisplayed()
        rule.onNodeWithContentDescription("Play").assertIsDisplayed()
    }
}
