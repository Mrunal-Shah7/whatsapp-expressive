package com.xenostar.zapfast.feature.conversation.send

import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.designsystem.theme.SchemeSource
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme
import com.xenostar.zapfast.core.model.DraftItem
import com.xenostar.zapfast.core.model.PickResult
import com.xenostar.zapfast.core.model.SendDraft
import com.xenostar.zapfast.core.model.SendItem
import com.xenostar.zapfast.core.model.SendOrigin
import com.xenostar.zapfast.core.samples.SampleConversations
import com.xenostar.zapfast.core.testing.FakeChatRepository
import com.xenostar.zapfast.core.testing.FakeComposerRepository
import com.xenostar.zapfast.core.testing.FakeSendDrafts
import com.xenostar.zapfast.core.testing.FakeUploadRepository
import com.xenostar.zapfast.feature.conversation.attaching
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** AC-4, AC-11 and AC-20 (spec 028): the send preview on its view model. */
@RunWith(AndroidJUnit4::class)
class SendScreenTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val maya = SampleConversations.maya
    private val drafts = FakeSendDrafts()
    private val uploads = FakeUploadRepository()
    private val viewModel by lazy {
        val chats = FakeChatRepository().apply { chats.value = listOf(maya) }
        SendViewModel(maya.id.value, attaching(drafts), uploads, chats, FakeComposerRepository())
    }
    private var turned by mutableIntStateOf(0)
    private var done = 0

    private fun show(vararg ids: String) {
        val items = ids.map { DraftItem(it, SendItem("content://$it", "image/jpeg", 5L, null, SendOrigin.Gallery)) }
        drafts.drafts.value = mapOf(maya.id to SendDraft(items, ids.first(), SendOrigin.Gallery))
        rule.setContent {
            ZapTheme(source = SchemeSource.Preview) { key(turned) { SendRoute(viewModel) { done++ } } }
        }
    }

    private fun back() = rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }

    @Test
    fun discardAsks() {
        show("a", "b")
        back()
        rule.onNodeWithText("Discard 2 items?").assertIsDisplayed()
        rule.onNodeWithText("Discard").performClick()
        rule.waitForIdle()
        assertEquals(1, done)
        assertTrue(uploads.batches.isEmpty())
    }

    @Test
    fun keepEditingStays() {
        show("a")
        rule.onNodeWithContentDescription("Close").performClick()
        rule.onNodeWithText("Discard 1 item?").assertIsDisplayed()
        rule.onNodeWithText("Keep editing").performClick()
        rule.onNodeWithText("Discard 1 item?").assertDoesNotExist()
        assertEquals(0, done)
    }

    @Test
    fun removingTheLastLeaves() {
        show("a")
        rule.onNodeWithContentDescription("Remove photo 1 of 1").performClick()
        rule.waitForIdle()
        assertEquals(1, done)
    }

    /** Two taps in a row show a thumbnail; only a later one takes it out. */
    @Test
    fun aDoubleTapTakesNothingOut() {
        show("a", "b")
        rule.onNode(hasContentDescription("Photo 2 of 2") and hasClickAction()).performClick()
        rule.onNodeWithContentDescription("Remove photo 2 of 2").performClick()
        rule.onNodeWithContentDescription("Remove photo 2 of 2").assertIsDisplayed()
        SystemClock.sleep(1_000)
        rule.onNodeWithContentDescription("Remove photo 2 of 2").performClick()
        rule.waitForIdle()
        assertEquals(listOf("a"), drafts.drafts.value.getValue(maya.id).items.map { it.id })
    }

    private fun assertShown(id: String, words: String) {
        rule.waitForIdle()
        assertEquals(id, viewModel.state.value.current)
        rule.onNodeWithContentDescription("Remove $words").assertIsDisplayed()
        // The strip's says "Remove": this is the page.
        rule.onNodeWithContentDescription(words.replaceFirstChar(Char::uppercase)).assertIsDisplayed()
    }

    /** The page, the ring and the caption are of one item, however it came to be shown. */
    @Test
    fun aTurnedPageIsTheCurrentItem() {
        show("a", "b", "c")
        rule.onNodeWithContentDescription("Photo 1 of 3").performTouchInput { swipeLeft() }
        assertShown("b", "photo 2 of 3")
    }

    /** Review of the screens (change 028): the caption went to an item that was not the one on screen. */
    @Test
    fun aTapWhileAPageComesBackIsNotLost() {
        show("a", "b", "c")
        val page = rule.onNode(hasContentDescription("Photo 1 of 3") and !hasClickAction())
        page.performTouchInput {
            down(center)
            moveBy(Offset(-60f, 0f))
            moveBy(Offset(-10f, 0f), delayMillis = 200)
        }
        rule.runOnIdle { viewModel.onShow("c") }
        rule.waitForIdle()
        page.performTouchInput { up() }
        assertShown("c", "photo 3 of 3")
    }

    @Test
    fun whatWasLeftOutIsSaid() {
        drafts.results.value = mapOf(maya.id to PickResult(1, leftOutTooLarge = true, leftOutOverCount = true))
        show("a")
        val both = "Files over 100 MB can't be sent yet. You can send up to 30 at a time"
        rule.onNodeWithText(both).assertIsDisplayed()
    }

    /** Each item has its own caption; turning the phone keeps the item and its caption. */
    @Test
    fun rotationKeepsTheCaption() {
        show("a", "b")
        rule.onNode(hasSetTextAction()).performTextInput("First")
        // Not the page, which is off screen, but the strip's.
        rule.runOnIdle { viewModel.onShow("b") }
        rule.waitForIdle()
        rule.onNodeWithText("First").assertDoesNotExist()
        rule.onNode(hasSetTextAction()).performTextInput("Second")
        turned++
        rule.waitForIdle()
        rule.onNodeWithText("Second").assertIsDisplayed()
        rule.onNodeWithContentDescription("Remove photo 2 of 2").assertIsDisplayed()
        rule.onNodeWithContentDescription("Send").performClick()
        rule.waitForIdle()
        assertEquals(listOf("First", "Second"), uploads.batches.single().items.map { it.caption })
        assertEquals(1, done)
    }

    @Test
    fun theSwitchesSayHowTheyStand() {
        show("a")
        fun said(label: String) = rule.onNodeWithContentDescription(label).fetchSemanticsNode()
            .config[SemanticsProperties.StateDescription]
        assertEquals("off" to "off", said("HD") to said("View once"))
        rule.onNodeWithContentDescription("HD").performClick()
        rule.onNodeWithContentDescription("View once").performClick()
        rule.waitForIdle()
        assertEquals("on" to "on", said("HD") to said("View once"))
    }
}
