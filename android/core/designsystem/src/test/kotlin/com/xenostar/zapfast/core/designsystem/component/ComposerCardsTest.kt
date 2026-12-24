package com.xenostar.zapfast.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.designsystem.motion.RecordingMotion
import com.xenostar.zapfast.core.designsystem.motion.RecordingTheme
import com.xenostar.zapfast.core.testing.setAnimatorScale
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val FRAME = 16L
private const val SETTLED = 3_000L
private const val PILL = "pill"

/** AC-5 and AC-9 (spec 025): the cards on the message box grow and fold, and never pass their end. */
@RunWith(AndroidJUnit4::class)
class ComposerCardsTest {
    @get:Rule
    val rule = createComposeRule()

    private val motion = RecordingMotion()
    private var reply by mutableStateOf<String?>(null)
    private var preview by mutableStateOf<Dp?>(null)

    @After
    fun restore() = setAnimatorScale(1f)

    @Composable
    private fun Card(name: String, height: Dp) = Box(Modifier.fillMaxWidth().height(height)) { Text(name) }

    private fun show() {
        rule.mainClock.autoAdvance = false
        rule.setContent {
            RecordingTheme(motion) {
                val name = reply
                val size = preview
                ComposerPill(
                    TextFieldValue(""),
                    {},
                    {},
                    {},
                    {},
                    Modifier.testTag(PILL),
                    replyCard = name?.let { { Card(it, 48.dp) } },
                    previewCard = size?.let { { Card("Preview", it) } }
                ) {}
            }
        }
        settle()
    }

    private fun settle() = rule.mainClock.advanceTimeBy(SETTLED)

    private fun height() = rule.onNodeWithTag(PILL).fetchSemanticsNode().size.height

    private fun frames(n: Int = 120) = List(n) {
        rule.mainClock.advanceTimeBy(FRAME)
        height()
    }

    /** From [from] to [to] in many steps, one way only. */
    private fun assertGlides(seen: List<Int>, from: Int, to: Int) {
        val all = listOf(from) + seen
        val ways = all.zipWithNext { a, b -> b - a }.filter { it != 0 }
        assertTrue("$all", if (to > from) ways.all { it > 0 } else ways.all { it < 0 })
        assertTrue("$all", ways.size > 3)
        assertEquals(to, seen.last())
    }

    private fun px(dp: Dp) = with(rule.density) { dp.roundToPx() }

    @Test
    fun aCardGrowsAndFoldsWithoutABounce() {
        show()
        val bare = height()
        reply = "Maya"
        assertGlides(frames(), bare, bare + px(48.dp))
        reply = null
        rule.mainClock.advanceTimeBy(FRAME * 3)
        // A folding card keeps its words.
        rule.onNodeWithText("Maya").assertExists()
        assertGlides(frames(), bare + px(48.dp), bare)
        rule.onNodeWithText("Maya").assertDoesNotExist()
        assertTrue("${motion.asked}", "default effects" in motion.asked && "default" !in motion.asked)
    }

    @Test
    fun anotherReplyOnlyChangesTheWords() {
        reply = "Maya"
        show()
        val with = height()
        reply = "Jonas"
        assertTrue(frames(20).all { it == with })
        rule.onNodeWithText("Jonas").assertExists()
    }

    /** Closed and opened again on the way: it turns round from where it is. */
    @Test
    fun reopeningTurnsRound() {
        reply = "Maya"
        show()
        val with = height()
        reply = null
        val halfway = frames(8).last()
        assertTrue("$halfway of $with", halfway in (with - px(48.dp) + 1) until with)
        reply = "Maya"
        val seen = frames()
        assertTrue("$seen", seen.first() >= halfway - px(8.dp))
        assertEquals(with, seen.last())
        assertTrue("$seen", seen.max() <= with)
    }

    @Test
    fun aLoadedPreviewGrows() {
        preview = 40.dp
        show()
        val loading = height()
        preview = 72.dp
        assertGlides(frames(), loading, loading + px(32.dp))
    }

    @Test
    fun oneOfTwoCardsFolds() {
        reply = "Maya"
        preview = 40.dp
        show()
        val both = height()
        reply = null
        assertGlides(frames(), both, both - px(48.dp))
        rule.onNodeWithText("Preview").assertExists()
    }

    /** A card there from the start, as after turning the phone, does not grow. */
    @Test
    fun aCardThereFromTheStartIsSimplyThere() {
        reply = "Maya"
        rule.mainClock.autoAdvance = false
        show()
        val with = height()
        assertTrue(frames(5).all { it == with })
        rule.onNodeWithText("Maya").assertExists()
    }

    /** Reduced motion: no size in between. */
    @Test
    fun reducedMotionIsInstant() {
        show()
        val bare = height()
        setAnimatorScale(0f)
        rule.mainClock.advanceTimeBy(FRAME * 3)
        reply = "Maya"
        val seen = frames(10)
        assertTrue("$seen", seen.all { it == bare || it == bare + px(48.dp) })
        assertEquals(bare + px(48.dp), seen.last())
    }
}
