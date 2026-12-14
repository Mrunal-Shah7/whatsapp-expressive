package com.xenostar.zapfast.feature.conversation

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme
import com.xenostar.zapfast.core.model.MessageContent
import com.xenostar.zapfast.core.testing.SampleChats
import com.xenostar.zapfast.core.testing.SampleConversations
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

private const val DAY_MS = 24 * 60 * 60 * 1000L
private const val PER_DAY = 25
private const val STEP_PX = 12f
private const val MAX_STEPS = 2_000

/** TR-046: the two bugs the owner saw on the phone. Rendered in [ZapTheme] only, with no `Surface`, as the app is. */
@RunWith(AndroidJUnit4::class)
class PhoneBugsTest {
    @get:Rule
    val rule = createComposeRule()

    /** The chat name in the top bar was near-black on the dark theme. */
    @Test
    @Config(qualifiers = "night")
    fun chatNameIsOnSurfaceInDark() {
        var onSurface = Color.Unspecified
        rule.setContent {
            ZapTheme {
                onSurface = MaterialTheme.colorScheme.onSurface
                SampleConversationScreen(mayaState)
            }
        }
        val layouts = mutableListOf<TextLayoutResult>()
        // The top bar comes first; the quote in a bubble carries the same name.
        rule.onAllNodesWithText("Maya Rodriguez", useUnmergedTree = true).onFirst()
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        assertEquals(onSurface, layouts.single().layoutInput.style.color)
    }

    /**
     * "Thursday" was drawn over "Yesterday" at the top of the list: the pinned pill of the top day stayed put while the
     * next day's pill scrolled under it. Scrolling up through the days, no two date pills may overlap.
     */
    @Test
    fun datePillsNeverOverlap() {
        val listState = LazyListState()
        val template = SampleConversations.mayaMessages.first().copy(content = MessageContent.Text("Trail notes"))
        val start = SampleChats.NOW.toEpochMilli() - 3 * DAY_MS
        val messages = (0 until 3 * PER_DAY).map { n ->
            template.copy(id = "p$n", timeMs = start + (n / PER_DAY) * DAY_MS + (n % PER_DAY) * 60_000L)
        }
        val conversation = SampleConversations.mayaConversation.copy(messages = messages)
        rule.setContent {
            ZapTheme {
                SampleConversationScreen(
                    mayaState.copy(items = sampleItems(conversation, false)),
                    listState = listState
                )
            }
        }
        rule.waitForIdle()
        var pinnedBesideNext = 0
        var steps = 0
        while (listState.canScrollForward && steps < MAX_STEPS) {
            rule.runOnIdle { listState.dispatchRawDelta(STEP_PX) }
            rule.waitForIdle()
            val pairs = datePills().let { pills ->
                pills.indices.flatMap { i -> pills.drop(i + 1).map { pills[i] to it } }
            }
            pairs.forEach { (a, b) ->
                assertTrue("pills overlap after $steps steps: $a and $b", !a.second.overlapsVertically(b.second))
            }
            pinnedBesideNext += pairs.count { (a, b) -> a.first != b.first }
            steps++
        }
        // The case was reached: two different days' pills were on screen together at some point.
        assertTrue(pinnedBesideNext > 0)
    }

    /** Every date pill on screen: its words and where it is drawn (clipped). */
    private fun datePills(): List<Pair<String, Rect>> {
        val days = listOf("Today", "Yesterday", "Tuesday", "Monday")
        return days.flatMap { day ->
            rule.onAllNodesWithText(day, useUnmergedTree = true).fetchSemanticsNodes().map { day to it.boundsInRoot }
        }.filter { it.second.height > 0f }
    }
}

private fun Rect.overlapsVertically(other: Rect) = top < other.bottom && other.top < bottom
