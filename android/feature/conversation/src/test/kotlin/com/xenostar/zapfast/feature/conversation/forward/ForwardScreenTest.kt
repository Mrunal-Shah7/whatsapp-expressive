package com.xenostar.zapfast.feature.conversation.forward

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.data.share.PickerRows
import com.xenostar.zapfast.core.designsystem.theme.SchemeSource
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme
import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.CoreState
import com.xenostar.zapfast.core.model.ForwardRequest
import com.xenostar.zapfast.core.model.LinkStatus
import com.xenostar.zapfast.core.model.PickerRow
import com.xenostar.zapfast.core.testing.FakeForwardRepository
import com.xenostar.zapfast.core.testing.FakeLinkRepository
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** AC-18 and AC-24 (spec 022): the forward screen with its real view model. */
@RunWith(AndroidJUnit4::class)
class ForwardScreenTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val forwards = FakeForwardRepository()
    private val rows = object : PickerRows {
        override val rows = MutableStateFlow<List<PickerRow>?>(
            listOf(PickerRow(ChatId("a"), "Maya"), PickerRow(ChatId("b"), "Hiking Crew", 5))
        )
    }
    private val link = FakeLinkRepository().apply { state.value = CoreState.Running(LinkStatus.Connected) }
    private val viewModel by lazy {
        ForwardViewModel(ForwardRequest(ChatId("from"), listOf("1", "2", "3"), true), rows, forwards, link)
    }
    private var turned by mutableIntStateOf(0)
    private var done = 0

    private fun show() = rule.setContent {
        ZapTheme(source = SchemeSource.Preview) { key(turned) { ForwardRoute(viewModel) { done++ } } }
    }

    @Test
    fun chooseAndSend() {
        show()
        rule.onNodeWithText("0 of 5 selected").assertIsDisplayed()
        rule.onNodeWithText("5 members", useUnmergedTree = true).assertIsDisplayed()
        rule.onNodeWithText("Hiking Crew").performClick()
        rule.onNodeWithText("1 of 5 selected").assertIsDisplayed()
        rule.onNodeWithText("3 messages · forwarded").assertIsDisplayed()
        rule.onNodeWithContentDescription("Forward to 1 chat").performClick()
        rule.waitForIdle()
        assertEquals(listOf(ChatId("b")), forwards.calls.single().to)
        assertEquals(1, done)
    }

    @Test
    fun turningThePhoneKeepsTheTicks() {
        show()
        rule.onNodeWithText("Maya").performClick()
        turned++
        rule.onNodeWithText("1 of 5 selected").assertIsDisplayed()
        rule.onNodeWithContentDescription("Remove Maya").performClick()
        rule.onNodeWithText("0 of 5 selected").assertIsDisplayed()
    }

    @Test
    fun backEndsTheSearchFirst() {
        show()
        rule.onNodeWithContentDescription("Search").performClick()
        rule.onNodeWithTag(FORWARD_SEARCH_TAG).performTextInput("zz")
        rule.onNodeWithText("No results for “zz”").assertIsDisplayed()
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        rule.onNodeWithText("Forward to…").assertIsDisplayed()
        rule.onNodeWithText("Maya").performClick()
        rule.onNodeWithText("1 of 5 selected").assertIsDisplayed()
        assertEquals(0, done)
    }

    @Test
    fun offlineItSaysSo() {
        link.state.value = CoreState.Running(LinkStatus.Connecting)
        show()
        rule.onNodeWithText("Maya").performClick()
        rule.onNodeWithContentDescription("Forward to 1 chat").performClick()
        rule.onNodeWithText("You're offline").assertIsDisplayed()
        assertTrue(forwards.calls.isEmpty())
    }
}
