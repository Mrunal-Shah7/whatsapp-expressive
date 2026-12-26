package com.xenostar.zapfast.feature.conversation

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.designsystem.theme.SchemeSource
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme
import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.PendingUpload
import com.xenostar.zapfast.core.model.UploadFailure
import com.xenostar.zapfast.core.model.UploadId
import com.xenostar.zapfast.core.model.UploadKind
import com.xenostar.zapfast.core.model.UploadMedia
import com.xenostar.zapfast.core.model.UploadState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** AC-12 and AC-20 (spec 028): what each state of an upload says and does. */
@RunWith(AndroidJUnit4::class)
class UploadBubbleTest {
    @get:Rule
    val rule = createComposeRule()

    private val done = mutableListOf<String>()
    private val actions = BubbleActions(
        onCancelUpload = { done += "cancel ${it.value}" },
        onRetryUpload = { done += "retry ${it.value}" },
        onSelectUpload = { done += "select ${it.upload.id.value}" }
    )

    private fun item(id: String, state: UploadState, kind: UploadKind = UploadKind.Photo) = ConvItem.Upload(
        PendingUpload(
            UploadId(id),
            ChatId("c"),
            kind,
            UploadMedia("image/jpeg", 2_000_000L, "Trail map.pdf", 4, 3, null, null),
            "*Look*",
            replies = false,
            viewOnce = false,
            hd = false,
            state = state,
            sentAtMs = 0L
        ),
        emptyList()
    )

    private fun show(selecting: Boolean, vararg items: ConvItem.Upload) = rule.setContent {
        ZapTheme(source = SchemeSource.Preview) {
            Column {
                for (item in items) {
                    UploadBubble(item, "12:41", actions, Picking(selecting, false, false) { done += "toggle" })
                }
            }
        }
    }

    private fun click(words: String): String? {
        val node = rule.onNodeWithContentDescription(words).fetchSemanticsNode()
        val action = node.config.getOrNull(SemanticsActions.OnClick)
        rule.runOnIdle { action?.action?.invoke() }
        return action?.label
    }

    @Test
    fun eachStateSaysAndDoesItsOwn() {
        show(
            selecting = false,
            item("w", UploadState.Waiting),
            item("c", UploadState.WaitingForConnection),
            item("p", UploadState.Preparing),
            item("u", UploadState.Uploading(40)),
            item("s", UploadState.Sending("m")),
            item("f", UploadState.Failed(UploadFailure.Network)),
            item("d", UploadState.Waiting, UploadKind.Document)
        )
        assertEquals("cancel", click("Photo, Look, Waiting, 12:41"))
        assertEquals("cancel", click("Photo, Look, Waiting for connection, 12:41"))
        assertEquals("cancel", click("Photo, Look, Preparing…, 12:41"))
        assertEquals("cancel", click("Photo, Look, 40 percent, 12:41"))
        assertEquals("too late to cancel", null, click("Photo, Look, Sending, 12:41"))
        assertEquals("retry", click("Photo, Look, Not sent, 12:41"))
        assertEquals("cancel", click("Document, Trail map.pdf, Look, Waiting, 12:41"))
        assertEquals(listOf("cancel w", "cancel c", "cancel p", "cancel u", "retry f", "cancel d"), done)
    }

    /** The badge takes the tap, not the picture round it: a touch beside it cancels nothing. */
    @Test
    fun onlyTheBadgeTakesATap() {
        show(selecting = false, item("u", UploadState.Uploading(40)))
        val bubble = rule.onNodeWithContentDescription("Photo, Look, 40 percent, 12:41")
        bubble.performTouchInput {
            down(topRight.copy(x = right - 40f, y = top + 40f))
            up()
        }
        rule.waitForIdle()
        assertEquals(emptyList<String>(), done)
    }

    @Test
    fun onlyAFailedOneIsSelected() {
        show(
            selecting = true,
            item("f", UploadState.Failed(UploadFailure.Network)),
            item("u", UploadState.Uploading(40))
        )
        click("Photo, Look, Not sent, 12:41")
        assertEquals(listOf("toggle"), done)
        click("Photo, Look, 40 percent, 12:41")
        assertEquals(1, done.size)
        val words = rule.onNodeWithContentDescription("Photo, Look, Not sent, 12:41").fetchSemanticsNode()
        assertEquals(false, words.config.getOrNull(SemanticsProperties.Selected))
    }
}
