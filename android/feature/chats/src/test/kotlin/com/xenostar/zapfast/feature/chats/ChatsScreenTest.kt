package com.xenostar.zapfast.feature.chats

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** AC-25 (spec 015): a row reads as one item, and a tap or a long-press does nothing yet. */
@RunWith(AndroidJUnit4::class)
class ChatsScreenTest {
    @get:Rule
    val rule = createComposeRule()

    private val mayaText =
        "Maya Rodriguez, 2 unread messages, pinned, Sounds great, see you at 7 at the trailhead, 12:48"

    @Test
    fun rowReadsAsOneItem() {
        rule.setContent { ZapTheme { SampleChatsScreen(ChatsUiState(rows = sampleRows)) } }
        rule.onNodeWithContentDescription(mayaText).assertExists()
        rule.onNodeWithContentDescription("Dad, pinned, typing, 11:58").assertExists()
    }

    @Test
    fun tapAndLongPressDoNothing() {
        var refreshes = 0
        rule.setContent { ZapTheme { SampleChatsScreen(ChatsUiState(rows = sampleRows), onRefresh = { refreshes++ }) } }
        rule.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.OnClick)).assertCountEquals(0)
        rule.onNodeWithContentDescription(mayaText).performClick()
        rule.onNodeWithContentDescription(mayaText).performTouchInput { longClick() }
        rule.onNodeWithContentDescription(mayaText).assertExists()
        assertEquals(0, refreshes)
    }
}
