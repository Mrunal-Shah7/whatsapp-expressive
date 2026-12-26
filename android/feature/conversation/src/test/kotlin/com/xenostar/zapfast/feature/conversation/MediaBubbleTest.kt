package com.xenostar.zapfast.feature.conversation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme
import com.xenostar.zapfast.core.model.Attachment
import com.xenostar.zapfast.core.model.ChatMessage
import com.xenostar.zapfast.core.model.DownloadFailure
import com.xenostar.zapfast.core.model.DownloadState
import com.xenostar.zapfast.core.model.MediaKind
import com.xenostar.zapfast.core.model.MessageContent
import com.xenostar.zapfast.core.samples.SampleConversations
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** AC-15 and AC-17 (spec 019): what TalkBack reads for media in each state, and a photo that cannot be drawn. */
@RunWith(AndroidJUnit4::class)
class MediaBubbleTest {
    @get:Rule
    val rule = createComposeRule()

    private var message by mutableStateOf(media(MediaKind.Photo))
    private var ui by mutableStateOf(MediaUi())
    private val taps = mutableListOf<String>()

    @Suppress("LongParameterList")
    private fun media(
        kind: MediaKind,
        path: String? = null,
        size: Long = 2_400_000L,
        seconds: Int? = null,
        name: String? = null,
        pages: Int? = null,
        caption: String? = null
    ): ChatMessage = SampleConversations.mayaMessages[0].copy(
        id = ID,
        fromMe = false,
        content = MessageContent.Media(
            kind,
            Attachment("application/octet-stream", size, 4, 3, seconds, name, pages, path, null),
            caption
        )
    )

    private fun show() = rule.setContent {
        ZapTheme {
            SampleConversationScreen(
                mayaState.copy(
                    items = sampleItems(SampleConversations.mayaConversation.copy(messages = listOf(message)), false)
                ),
                media = ui,
                bubbleActions = BubbleActions(onMediaTap = { taps += it.id })
            )
        }
    }

    /** The bubble starts with [words], and a double tap does [action]. */
    private fun reads(words: String, action: String) {
        rule.waitForIdle()
        val node = rule.onNodeWithContentDescription(words, substring = true).fetchSemanticsNode()
        assertEquals(action, node.config[SemanticsActions.OnClick].label)
    }

    @Test
    fun eachStateIsRead() {
        show()
        reads("Photo, Not downloaded, 2.4 MB, ", "download")
        ui = MediaUi(downloads = mapOf(ID to DownloadState.Running(40)))
        reads("Photo, Downloading, 40 percent, ", "cancel")
        ui = MediaUi(downloads = mapOf(ID to DownloadState.Running(null)))
        reads("Photo, Downloading, ", "cancel")
        ui = MediaUi(downloads = mapOf(ID to DownloadState.Failed(DownloadFailure.Other)))
        reads("Photo, Download failed, ", "retry")
        ui = MediaUi(downloads = mapOf(ID to DownloadState.Failed(DownloadFailure.Unavailable)))
        reads("Photo, No longer available, ", "retry")
    }

    @Test
    fun eachKindIsRead() {
        show()
        message = media(MediaKind.Video, path = "/missing", seconds = 42, caption = "Tiny goat at the farm")
        reads("Video, 42 seconds, Tiny goat at the farm, ", "play")
        ui = MediaUi(playing = ID)
        reads("Video, 42 seconds, Tiny goat at the farm, ", "pause")
        ui = MediaUi()
        message = media(MediaKind.Video, seconds = 135)
        reads("Video, 2 minutes 15 seconds, Not downloaded, 2.4 MB, ", "download")
        message = media(MediaKind.Gif, path = "/missing")
        reads("GIF, ", "open")
        message = media(MediaKind.Document, name = "report.pdf", pages = 12)
        reads("Document, report.pdf, PDF, 12 pages, 2.4 MB, Not downloaded, ", "download")
    }

    /** Until item 14's screens: the labelled bubble of before, which opens nothing (plan 029, "Keeping today's bubbles"). */
    @Test
    fun aSoundIsItsNameAndLength() {
        message = media(MediaKind.Voice, path = "/missing", seconds = 42)
        show()
        rule.onNodeWithContentDescription("Voice message, 42 seconds, ", substring = true).performClick()
        rule.onNodeWithText("Voice message (0:42)", useUnmergedTree = true).assertExists()
        message = media(MediaKind.Audio)
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Audio, ", substring = true).performClick()
        rule.onNodeWithText("Audio", useUnmergedTree = true).assertExists()
        rule.waitForIdle()
        assertTrue("$taps", taps.isEmpty())
    }

    /** Missing details are left out, not read as zero. */
    @Test
    fun unknownDetailsAreLeftOut() {
        message = media(MediaKind.Document, size = 0)
        show()
        reads("Document, Not downloaded, ", "download")
        rule.onNodeWithText("Document", useUnmergedTree = true).assertExists()
        message = media(MediaKind.Video, size = 0)
        reads("Video, Not downloaded, ", "download")
    }

    @Test
    fun anUndecodablePhotoSaysSo() {
        message = media(MediaKind.Photo, path = "/missing")
        ui = MediaUi(undecodable = setOf(ID))
        show()
        rule.onNodeWithText("Can't show this photo", useUnmergedTree = true).assertExists()
        reads("Photo, Can't show this photo, ", "open")
        rule.onNodeWithContentDescription("Photo, ", substring = true).performClick()
        assertEquals(listOf(ID), taps)
    }

    private companion object {
        const val ID = "m1"
    }
}
