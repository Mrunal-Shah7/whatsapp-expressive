package com.xenostar.zapfast.feature.conversation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.input.TextFieldValue
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme
import com.xenostar.zapfast.core.model.LinkCard
import com.xenostar.zapfast.feature.conversation.ComposerUi.Mode
import com.xenostar.zapfast.feature.conversation.ComposerUi.PreviewUi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** AC-1, AC-7, AC-8, AC-12, AC-16 (spec 018): the conversation's composer and what it tells the view model. */
@RunWith(AndroidJUnit4::class)
class ConversationComposerTest {
    @get:Rule
    val rule = createComposeRule()

    private val calls = mutableListOf<String>()
    private val callbacks = ComposerCallbacks(
        onValueChange = { calls += "type:${it.text}" },
        onSend = { calls.add("send") },
        onSave = { calls.add("save") },
        onCancel = { calls += "cancel" },
        onClosePreview = { calls += "close" },
        onAttach = { calls += "attach:$it" }
    )

    private fun show(state: ComposerUi) = rule.setContent { ZapTheme { ConversationComposer(state, callbacks) } }

    /** Review of change 028: an edit made a new field, and the keyboard closed. */
    @Test
    fun theFieldStaysThroughAnEdit() {
        var state by mutableStateOf(ComposerUi())
        rule.setContent { ZapTheme { ConversationComposer(state, callbacks) } }
        rule.onNode(hasSetTextAction()).performClick().assertIsFocused()
        state = state.copy(mode = ComposerUi.Mode.Edit("m", "Hi"))
        rule.onNode(hasSetTextAction()).assertIsFocused()
        state = state.copy(mode = ComposerUi.Mode.Normal)
        rule.onNode(hasSetTextAction()).assertIsFocused()
    }

    /** AC-1: a field, no emoji, and a mic that reads as unavailable. */
    @Test
    fun writableChatShowsFieldAndInertMic() {
        show(ComposerUi())
        rule.onNode(hasSetTextAction()).performTextInput("Hi")
        assertEquals(listOf("type:Hi"), calls)
        val mic = rule.onNodeWithContentDescription("Record voice message").fetchSemanticsNode().config
        assertEquals("unavailable", mic[SemanticsProperties.StateDescription])
        rule.onNodeWithContentDescription("Emoji").assertDoesNotExist()
    }

    /** AC-1 (spec 028): the camera button opens the sheet on the camera's page. */
    @Test
    fun attachAndCameraOpenTheSheet() {
        show(ComposerUi())
        rule.onNodeWithContentDescription("Attach").performClick()
        rule.onNodeWithContentDescription("Camera").performClick()
        assertEquals(listOf("attach:Share", "attach:Camera"), calls)
    }

    /** A text can become a caption (spec 028), so Attach stays beside it. */
    @Test
    fun textHidesOnlyTheCamera() {
        show(ComposerUi(value = TextFieldValue("Hi"), canSend = true))
        rule.onNodeWithContentDescription("Attach").assertExists()
        rule.onNodeWithContentDescription("Camera").assertDoesNotExist()
    }

    @Test
    fun editingHidesAttachAndCamera() {
        show(ComposerUi(mode = Mode.Edit("m3", "Old")))
        rule.onNodeWithContentDescription("Attach").assertDoesNotExist()
        rule.onNodeWithContentDescription("Camera").assertDoesNotExist()
    }

    @Test
    fun sendTakesTheTap() {
        show(ComposerUi(value = TextFieldValue("See you"), canSend = true))
        rule.onNodeWithContentDescription("Send").performClick()
        assertEquals(listOf("send"), calls)
    }

    /** AC-7: the reply card names the sender and closes. */
    @Test
    fun replyCardNamesAndCloses() {
        show(ComposerUi(mode = Mode.Reply("m6", "Maya", "Sounds great")))
        rule.onNodeWithText("Replying to Maya").assertExists()
        rule.onNodeWithText("Sounds great").assertExists()
        rule.onNodeWithContentDescription("Cancel reply").performClick()
        assertEquals(listOf("cancel"), calls)
    }

    @Test
    fun replyToYourself() {
        show(ComposerUi(mode = Mode.Reply("m3", null, "Mine")))
        rule.onNodeWithText("Replying to yourself").assertExists()
    }

    /** AC-8: editing shows its card and saves through the check button. */
    @Test
    fun editCardAndSave() {
        show(ComposerUi(value = TextFieldValue("New"), mode = Mode.Edit("m3", "Old\nsecond line"), canSend = true))
        rule.onNodeWithText("Editing message").assertExists()
        rule.onNodeWithText("Old").assertExists()
        rule.onNodeWithContentDescription("Save edit").performClick()
        rule.onNodeWithContentDescription("Cancel edit").performClick()
        assertEquals(listOf("save", "cancel"), calls)
    }

    /** AC-12: the preview card loads, shows the card and closes. */
    @Test
    fun previewCardLoadsShowsAndCloses() {
        val card = LinkCard("https://www.trails.example.org/eagle-ridge", "Eagle Ridge Trail — conditions", null, null)
        var state by mutableStateOf(ComposerUi(preview = PreviewUi.Loading(card.url)))
        rule.setContent { ZapTheme { ConversationComposer(state, callbacks) } }
        rule.onNodeWithText("Loading preview…").assertExists()
        state = state.copy(preview = PreviewUi.Shown(card))
        rule.waitForIdle()
        rule.onNodeWithText("Eagle Ridge Trail — conditions").assertExists()
        rule.onNodeWithText("trails.example.org").assertExists()
        rule.onNodeWithContentDescription("Remove preview").performClick()
        assertEquals(listOf("close"), calls)
    }

    /** AC-16: the state's text form names no text, name or link. */
    @Test
    fun composerUiToStringHidesText() {
        val card = LinkCard("https://trails.example.org/eagle-ridge", "Eagle Ridge", "Dry", null)
        val shown = listOf(
            ComposerUi(TextFieldValue("Secret plan"), Mode.Reply("m1", "Maya", "Trail?"), PreviewUi.Shown(card)),
            ComposerUi(TextFieldValue("x"), Mode.Edit("m1", "Old words"), PreviewUi.Loading(card.url))
        ).joinToString { it.toString() }
        for (word in listOf("Secret", "Maya", "Trail", "Eagle", "trails.example", "Old words", "m1")) {
            assertFalse(word, word in shown)
        }
    }
}
