package com.xenostar.zapfast.feature.onboarding.link

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.designsystem.theme.SchemeSource
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val DENSITY = 2f

/** AC-10 and AC-11 (spec 027): what has to be read on Link is there whole, at every font size and width. */
@RunWith(AndroidJUnit4::class)
class ReadableTest {
    @get:Rule
    val rule = createComposeRule()

    private var width by mutableStateOf(390)
    private var font by mutableStateOf(1f)
    private var state by mutableStateOf(
        LinkUiState(
            country = COUNTRIES[1],
            number = "4155550132",
            code = ShownCode("K7QX29MD", 52),
            qr = ShownQr("zapfast-test", 14),
            status = LinkStatusLine.Waiting,
            ready = true
        )
    )

    private fun show() = rule.setContent {
        CompositionLocalProvider(LocalDensity provides Density(DENSITY, font)) {
            ZapTheme(source = SchemeSource.Preview) {
                Box(Modifier.size(width.dp, 844.dp)) { LinkScreen(state, LinkActions()) }
            }
        }
    }

    private fun text(shown: String): TextLayoutResult {
        val results = mutableListOf<TextLayoutResult>()
        val node = rule.onNodeWithText(shown, useUnmergedTree = true).fetchSemanticsNode()
        node.config[SemanticsActions.GetTextLayoutResult].action!!(results)
        return results.single()
    }

    /** Every letter of [shown] is there, and no line ends inside a word. */
    private fun whole(where: String, shown: String) {
        val layout = text(shown)
        val lines = (0 until layout.lineCount).map { layout.getLineStart(it) to layout.getLineEnd(it, true) }
        assertEquals("$where: all of \"$shown\"", shown.length, lines.last().second)
        for ((start, _) in lines.drop(1)) {
            assertEquals("$where: \"$shown\" breaks in a word at $start", ' ', shown[start - 1])
        }
        val widest = (0 until layout.lineCount).maxOf { layout.getLineRight(it) }
        assertTrue("$where: \"$shown\" is cut, $widest of ${layout.size.width}", widest <= layout.size.width + 0.5f)
    }

    @Test
    fun theCodeIsWholeOnOneLine() {
        show()
        for (code in listOf("K7QX29MD", "WWWWWWWW")) {
            state = state.copy(code = ShownCode(code, 52))
            val shown = code.chunked(4).joinToString("-")
            for (w in listOf(360, 390, 411)) {
                for (f in listOf(1f, 1.15f, 1.3f, 2f)) {
                    width = w
                    font = f
                    rule.waitForIdle()
                    val where = "$w dp, $f"
                    val layout = text(shown)
                    assertEquals(where, 1, layout.lineCount)
                    assertEquals(where, shown.length, layout.getLineEnd(0, true))
                    val node = rule.onNodeWithText(shown).fetchSemanticsNode()
                    val last = node.positionInRoot.x + layout.getBoundingBox(shown.length - 1).right
                    val copy = rule.onNodeWithContentDescription("Copy code").fetchSemanticsNode().boundsInRoot
                    assertTrue("$where: ends at $last, copy at ${copy.left}", last <= copy.left)
                    // Never hard to read: at least two thirds of the size it has where it fits.
                    val line = layout.multiParagraph.getLineHeight(0) / DENSITY
                    assertTrue("$where: a line of $line dp", line >= 26f)
                }
            }
        }
    }

    /** A code that fits is drawn as before the change. */
    @Test
    fun aCodeThatFitsKeepsItsSize() {
        show()
        rule.waitForIdle()
        val wide = text("K7QX-29MD").getBoundingBox(8).right
        width = 411
        rule.waitForIdle()
        assertEquals(wide, text("K7QX-29MD").getBoundingBox(8).right, 0f)
    }

    @Test
    fun theCodeTabsWordsAreWhole() {
        show()
        for (w in listOf(360, 390)) {
            for (f in listOf(1f, 1.3f, 2f)) {
                width = w
                font = f
                rule.waitForIdle()
                whole("$w dp, $f", "Country")
                assertEquals(1, text("Country").lineCount)
                whole("$w dp, $f", "4155550132")
            }
        }
    }

    @Test
    fun theQrTabsPiecesAreWholeAndStayWhereTheyAre() {
        state = state.copy(tab = LinkTab.Qr)
        show()
        for (w in listOf(360, 390)) {
            for (f in listOf(1f, 1.3f, 2f)) {
                width = w
                font = f
                val under =
                    (0..60).map { seconds ->
                        state = state.copy(qr = ShownQr("zapfast-test", seconds))
                        rule.waitForIdle()
                        val time = "Refreshes in ${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}"
                        whole("$w dp, $f", time)
                        top(time) > top("Brightness boosted")
                    }
                whole("$w dp, $f", "Brightness boosted")
                assertEquals("$w dp, $f: they change places", 1, under.distinct().size)
                if (w == 390 && f == 1f) assertTrue("side by side", !under.first())
            }
        }
    }

    private fun top(shown: String) =
        rule.onNodeWithText(shown, useUnmergedTree = true).fetchSemanticsNode().positionInRoot.y
}
