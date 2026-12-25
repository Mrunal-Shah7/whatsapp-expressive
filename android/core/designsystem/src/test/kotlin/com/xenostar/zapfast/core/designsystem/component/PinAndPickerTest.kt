package com.xenostar.zapfast.core.designsystem.component

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.designsystem.theme.SchemeSource
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Change 022, part 2: the pinned banner, its sheets and what a chat picker is made of. */
@RunWith(AndroidJUnit4::class)
class PinAndPickerTest {
    @get:Rule
    val rule = createComposeRule()

    private val done = mutableListOf<String>()

    private fun show(content: @Composable () -> Unit) =
        rule.setContent { ZapTheme(source = SchemeSource.Preview) { content() } }

    private val words = BannerWords("PINNED · 1 OF 2", "Meet at seven", "Pinned message 1 of 2: Meet at seven")

    @Test
    fun theBannerGoesAndItsChevronOpens() {
        show {
            PinnedBanner(words, "Go to message", { done += "go" }, "Show all pinned messages", { done += "all" })
        }
        rule.onNodeWithContentDescription(words.spoken).performClick()
        rule.onNodeWithContentDescription("Show all pinned messages").performClick()
        assertEquals(listOf("go", "all"), done)
    }

    @Test
    fun oneAloneHasNoChevron() {
        show { PinnedBanner(words, "Go to message", {}, "Show all pinned messages", null) }
        rule.onNodeWithContentDescription("Show all pinned messages").assertDoesNotExist()
    }

    @Test
    fun theTimesAreChosenThenConfirmed() {
        var chosen by mutableIntStateOf(1)
        show {
            PinTimeSheet(
                "How long",
                listOf("24 hours", "7 days", "30 days"),
                chosen,
                { chosen = it },
                "Pin",
                { done += "pin $chosen" },
                "Cancel",
                { done += "cancel" }
            )
        }
        rule.onNodeWithText("7 days").assertIsSelected()
        rule.onNodeWithText("30 days").performClick()
        rule.onNodeWithText("30 days").assertIsSelected()
        rule.onNodeWithText("Pin").performClick()
        rule.onNodeWithText("Cancel").performClick()
        assertEquals(listOf("pin 2", "cancel"), done)
    }

    @Test
    fun thePinsListGoesToOne() {
        val rows = listOf(PinRow("a", "First", "Ada"), PinRow("b", "Second", "You"))
        show { PinsSheet("Pinned messages", rows, { done += it }, {}) }
        rule.onNodeWithText("Second").performClick()
        assertEquals(listOf("b"), done)
    }

    @Test
    fun aRowIsOneSwitch() {
        show { PickRow("a", "Crew", "5 members", checked = true, enabled = true, onToggle = { done += "toggle" }) }
        rule.onNodeWithText("Crew").assertIsOn().performClick()
        assertEquals(listOf("toggle"), done)
    }

    @Test
    fun aRowWaitsForTheLimit() {
        show { PickRow("a", "Crew", null, checked = false, enabled = false, onToggle = { done += "toggle" }) }
        rule.onNodeWithText("Crew").assertIsNotEnabled().performClick()
        assertEquals(emptyList<String>(), done)
    }

    @Test
    fun aChosenChatIsTakenOutAndADimmedSendStillAnswers() {
        show {
            androidx.compose.foundation.layout.Column {
                ChosenChat("a", "Maya", "Remove Maya", { done += "remove" })
                SendBar("Maya", "1 message", "Forward to 1 chat", dimmed = true, onSend = { done += "send" })
            }
        }
        rule.onNodeWithContentDescription("Remove Maya").performClick()
        rule.onNodeWithContentDescription("Forward to 1 chat").performClick()
        assertEquals(listOf("remove", "send"), done)
    }
}
