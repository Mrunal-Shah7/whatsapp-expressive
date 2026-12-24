package com.xenostar.zapfast.feature.chats

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.height
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.designsystem.component.ZapLargeTitleBarState
import com.xenostar.zapfast.core.designsystem.component.rememberZapLargeTitleBarState
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme
import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.samples.SampleChats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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
    fun aTapOpensTheChatAndALongPressDoesNothing() {
        var refreshes = 0
        val opened = mutableListOf<ChatId>()
        rule.setContent {
            ZapTheme {
                SampleChatsScreen(ChatsUiState(rows = sampleRows), onRefresh = { refreshes++ }, onOpenChat = {
                    opened +=
                        it
                })
            }
        }
        rule.onNodeWithContentDescription(mayaText).assert(SemanticsMatcher.keyIsDefined(SemanticsActions.OnClick))
        rule.onNodeWithContentDescription(mayaText).performClick()
        assertEquals(listOf(SampleChats.maya), opened)
        rule.onNodeWithContentDescription(mayaText).performTouchInput { longClick() }
        assertEquals(1, opened.size)
        assertEquals(0, refreshes)
    }

    @Test
    fun titleCollapsesOnScroll() {
        val many = (0 until 6).flatMap { n -> sampleRows.map { it.copy(id = ChatId("${it.id.value}-$n")) } }
        lateinit var bar: ZapLargeTitleBarState
        rule.setContent {
            ZapTheme {
                bar = rememberZapLargeTitleBarState()
                SampleChatsScreen(ChatsUiState(rows = many), bar)
            }
        }
        val before = rule.onNodeWithText("Chats").getUnclippedBoundsInRoot().height
        rule.onRoot().performTouchInput { swipeUp() }
        rule.waitForIdle()
        val after = rule.onNodeWithText("Chats").getUnclippedBoundsInRoot().height
        assertTrue("title $before -> $after, fraction ${bar.collapsedFraction}", after < before)
    }

    /** AC-1 (spec 026): a count, a dot and a muted count are heavier; read is not; the row keeps its height. */
    @Test
    fun unreadChatsAreHeavier() {
        val base = sampleRows.first { it.name == "Lena Fischer" }
        var row by mutableStateOf(base.copy(unread = null))
        rule.setContent { ZapTheme { SampleChatsScreen(ChatsUiState(rows = listOf(row))) } }
        fun weight(text: String): FontWeight? {
            val results = mutableListOf<TextLayoutResult>()
            val node = rule.onNodeWithText(text, useUnmergedTree = true).fetchSemanticsNode()
            node.config[SemanticsActions.GetTextLayoutResult].action!!(results)
            return results.single().layoutInput.style.fontWeight
        }
        fun height() = rule.onNodeWithContentDescription("Lena", substring = true).fetchSemanticsNode().size.height
        val read = height()
        assertEquals(FontWeight(560), weight("Lena Fischer"))
        assertEquals(FontWeight(600), weight("11:20"))
        val kinds = listOf(Badge.Count(3) to false, Badge.Dot to false, Badge.Count(3) to true)
        for ((badge, muted) in kinds) {
            row = base.copy(unread = badge, muted = muted)
            rule.waitForIdle()
            assertEquals("$badge", FontWeight(700), weight("Lena Fischer"))
            assertEquals("$badge", FontWeight(700), weight("11:20"))
            assertEquals("$badge", read, height())
        }
        row = base.copy(unread = null)
        rule.waitForIdle()
        assertEquals(FontWeight(560), weight("Lena Fischer"))
    }
}
