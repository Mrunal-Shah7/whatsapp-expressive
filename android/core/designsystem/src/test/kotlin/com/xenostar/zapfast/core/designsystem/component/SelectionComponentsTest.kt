package com.xenostar.zapfast.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.designsystem.expressive.ToolbarItem
import com.xenostar.zapfast.core.designsystem.expressive.ZapSelectionToolbar
import com.xenostar.zapfast.core.designsystem.generated.ZapIcons
import com.xenostar.zapfast.core.designsystem.theme.SchemeSource
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Change 022: the pieces a selection is made of. */
@RunWith(AndroidJUnit4::class)
class SelectionComponentsTest {
    @get:Rule
    val rule = createComposeRule()

    private val done = mutableListOf<String>()

    private fun show(content: @Composable () -> Unit) =
        rule.setContent { ZapTheme(source = SchemeSource.Preview) { content() } }

    @Test
    fun aDimmedToolbarButtonStillTakesTheTap() {
        show {
            ZapSelectionToolbar(
                listOf(
                    ToolbarItem(ZapIcons.Reply, "Reply", filled = true) { done += "reply" },
                    ToolbarItem(ZapIcons.Star, "Star", dimmed = true) { done += "star" }
                )
            )
        }
        rule.onNodeWithContentDescription("Reply").performClick()
        rule.onNodeWithContentDescription("Star").performClick()
        assertEquals(listOf("reply", "star"), done)
    }

    /** Change 022, part 2: six buttons do not fit 280 dp, and the last can still be reached. */
    @Test
    fun aNarrowToolbarScrolls() {
        val icons =
            listOf(ZapIcons.Reply, ZapIcons.Forward, ZapIcons.ContentCopy, ZapIcons.Star, ZapIcons.Pin, ZapIcons.Info)
        show {
            Box(Modifier.width(280.dp)) {
                ZapSelectionToolbar(icons.mapIndexed { i, icon -> ToolbarItem(icon, "b$i") { done += "b$i" } })
            }
        }
        rule.onNodeWithContentDescription("b5").performScrollTo().performClick()
        assertEquals(listOf("b5"), done)
    }

    @Test
    fun theQuickBarMarksTheOwnersReaction() {
        show {
            QuickReactionBar(
                listOf("👍", "❤️"),
                current = "❤️",
                label = { emoji, current -> if (current) "Remove $emoji" else "React $emoji" },
                onPick = { done += it }
            )
        }
        rule.onNodeWithContentDescription("Remove ❤️").assertIsSelected().performClick()
        rule.onNodeWithContentDescription("React 👍").performClick()
        assertEquals(listOf("❤️", "👍"), done)
    }

    private val three = listOf(
        ReactionRow("me", "You", "👍", "Tap to remove") { done += "remove" },
        ReactionRow("a", "Ada", "👍"),
        ReactionRow("n", "Nina", "❤️")
    )

    @Test
    fun theReactionsSheetHasATabForEachEmoji() {
        show { ReactionsSheet("Reactions", "All", three) {} }
        rule.onNodeWithText("All 3").assertIsOn()
        rule.onNodeWithText("👍 2").assertIsOff()
        rule.onNodeWithText("❤️ 1").performClick()
        rule.onNodeWithText("Nina").assertIsDisplayed()
        rule.onNodeWithText("Ada").assertDoesNotExist()
        rule.onNodeWithText("All 3").performClick()
        rule.onNodeWithText("You").performClick()
        assertEquals(listOf("remove"), done)
    }

    @Test
    fun theReactionsSheetFollowsAChange() {
        var rows by mutableStateOf(three)
        show { ReactionsSheet("Reactions", "All", rows) {} }
        rule.onNodeWithText("❤️ 1").performClick()
        rows = three.take(2)
        rule.waitForIdle()
        rule.onNodeWithText("All 2").assertIsOn()
        rule.onNodeWithText("Ada").assertIsDisplayed()
    }

    @Test
    fun theTextSheetStartsWithAllOfItSelected() {
        show { SelectTextSheet("Select text", AnnotatedString("Hi @Nina")) {} }
        val field = rule.onNodeWithTag(SELECT_TEXT_TAG).fetchSemanticsNode().config
        assertEquals(TextRange(0, 8), field[SemanticsProperties.TextSelectionRange])
        assertEquals(true, field[SemanticsProperties.Focused])
    }

    @Test
    fun theDialogsAnswers() {
        show {
            ChoiceDialog("Delete message?", listOf(Choice("Delete for me") { done += "me" }, Choice("Cancel") {})) {}
        }
        rule.onNodeWithText("Delete message?").assertIsDisplayed()
        rule.onNodeWithText("Delete for me").performClick()
        assertEquals(listOf("me"), done)
    }
}
