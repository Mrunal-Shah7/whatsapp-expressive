package com.xenostar.zapfast.feature.conversation

import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.data.PhoneHistory
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme
import com.xenostar.zapfast.core.testing.SampleConversations
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** AC-1, AC-6, AC-16, AC-18 (spec 016): the screen's controls and what TalkBack reads. */
@RunWith(AndroidJUnit4::class)
class ConversationScreenTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun composerAndBarActions() {
        var backs = 0
        rule.setContent { ZapTheme { SampleConversationScreen(mayaState, onBack = { backs++ }) } }
        rule.onNodeWithText("Maya Rodriguez").assertExists()
        rule.onNodeWithText("online").assertExists()
        rule.onNodeWithContentDescription("Back").performClick()
        assertEquals(1, backs)
        rule.onNodeWithText("Message", useUnmergedTree = true).assertExists()
        rule.onNodeWithContentDescription("Video call").assertDoesNotExist()
        rule.onNodeWithContentDescription("Voice call").assertDoesNotExist()
    }

    @Test
    fun composerIsDisabled() {
        rule.setContent { ZapTheme { SampleConversationScreen(mayaState) } }
        rule.onNodeWithTag(COMPOSER_TAG).assertIsNotEnabled()
        rule.onNode(androidx.compose.ui.test.hasSetTextAction()).assertDoesNotExist()
    }

    @Test
    fun bubblesReadAsOneItem() {
        rule.setContent { ZapTheme { SampleConversationScreen(mayaState) } }
        rule.onNodeWithContentDescription("Sounds great, see you at 7 at the trailhead, 12:48").assertExists()
        rule.onNodeWithContentDescription("Yes, dry all weekend. Perfect timing", substring = true).assertExists()
        rule.onNodeWithContentDescription("12:40, Read", substring = true).assertExists()
    }

    @Test
    fun tryAgainAsksAgain() {
        var tries = 0
        val conversation = SampleConversations.mayaConversation.copy(
            archiveComplete = true,
            phone = PhoneHistory.NoAnswer
        )
        rule.setContent {
            ZapTheme {
                SampleConversationScreen(mayaState.copy(items = sampleItems(conversation, false)), onTryAgain = {
                    tries++
                })
            }
        }
        rule.onNodeWithText("Try again").performClick()
        assertEquals(1, tries)
    }

    @Test
    fun mentionShowsTheName() {
        // Without the typing bubble: its dots animate for ever, so the test clock would never be idle.
        val still = groupState.copy(items = groupState.items.filterNot { it is ConvItem.Typing })
        rule.setContent { ZapTheme { SampleConversationScreen(still) } }
        rule.onNodeWithContentDescription("@You can you bring the spare poles?", substring = true).assertExists()
    }
}
