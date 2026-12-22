package com.xenostar.zapfast.feature.chats

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.designsystem.theme.SchemeSource
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme
import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.testing.RecordingHaptics
import com.xenostar.zapfast.core.testing.setAnimatorScale
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val NAME = "Lena Fischer"

/** AC-2 and AC-12 (spec 026): a row under a finger. */
@RunWith(AndroidJUnit4::class)
class RowPressTest {
    @get:Rule
    val rule = createComposeRule()

    private val opened = mutableListOf<ChatId>()
    private val haptics = RecordingHaptics()
    private var full = 0f

    @After
    fun restore() = setAnimatorScale(1f)

    private fun width() = rule.onNodeWithText(NAME, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.width

    private fun row() = rule.onNodeWithContentDescription(NAME, substring = true)

    /** How large the row is drawn, frame by frame; 1 is full. */
    private fun sizes(frames: Int) = List(frames) {
        rule.mainClock.advanceTimeByFrame()
        width() / full
    }

    private fun show() {
        // Four times over, so the list scrolls; only the first round keeps its names.
        val many =
            List(4) { n ->
                sampleRows.map { it.copy(id = ChatId("${it.id.value}-$n"), name = if (n == 0) it.name else "Other $n") }
            }
        rule.setContent {
            ZapTheme(source = SchemeSource.Preview) {
                CompositionLocalProvider(LocalHapticFeedback provides haptics) {
                    SampleChatsScreen(ChatsUiState(rows = many.flatten()), onOpenChat = { opened += it })
                }
            }
        }
        rule.waitForIdle()
        full = width()
        rule.mainClock.autoAdvance = false
    }

    @Test
    fun aHeldRowShrinksAndSpringsBack() {
        show()
        row().performTouchInput { down(center) }
        assertTrue("waits before it shows", sizes(5).all { it == 1f })
        assertEquals(0.98f, sizes(60).last(), 0.002f)
        row().performTouchInput { up() }
        assertEquals(1f, sizes(60).last(), 0f)
        assertTrue("no haptic", haptics.played.isEmpty())
    }

    @Test
    fun aQuickTapShowsAndOpens() {
        show()
        row().performTouchInput {
            down(center)
            advanceEventTime(30)
            up()
        }
        val seen = sizes(60)
        assertTrue("$seen", seen.min() < 0.998f)
        assertEquals(1f, seen.last(), 0f)
        assertEquals(1, opened.size)
    }

    @Test
    fun slidingOffSpringsBackAndOpensNothing() {
        show()
        row().performTouchInput { down(center) }
        sizes(30)
        row().performTouchInput { moveTo(Offset(width + 40f, center.y)) }
        assertEquals("while the finger is still down", 1f, sizes(60).last(), 0f)
        row().performTouchInput { up() }
        assertTrue(opened.isEmpty())
    }

    @Test
    fun aScrollBeforeThePressShowsNothing() {
        show()
        row().performTouchInput {
            down(center)
            repeat(4) { moveBy(Offset(0f, -12f)) }
        }
        assertTrue(sizes(30).all { it == 1f })
        row().performTouchInput { up() }
        sizes(30)
        assertTrue(opened.isEmpty())
    }

    @Test
    fun aScrollAfterThePressSpringsBack() {
        show()
        row().performTouchInput { down(center) }
        assertTrue(sizes(30).last() < 0.99f)
        row().performTouchInput { repeat(4) { moveBy(Offset(0f, -12f)) } }
        assertEquals(1f, sizes(60).last(), 0f)
        row().performTouchInput { up() }
        sizes(10)
        assertTrue(opened.isEmpty())
    }

    @Test
    fun afterALongHoldTheListScrolls() {
        show()
        row().performTouchInput { down(center) }
        sizes(60)
        row().performTouchInput { repeat(4) { moveBy(Offset(0f, -12f)) } }
        assertEquals("the list still scrolls", 1f, sizes(60).last(), 0f)
        row().performTouchInput { up() }
        sizes(10)
        assertTrue(opened.isEmpty())
    }

    /** Held as long as a long press and let go in its place. */
    @Test
    fun aLongHoldLetGoOpensNothing() {
        show()
        row().performTouchInput { down(center) }
        sizes(60)
        row().performTouchInput { up() }
        assertEquals(1f, sizes(60).last(), 0f)
        assertTrue(opened.isEmpty())
    }

    @Test
    fun reducedMotionDoesNotShrink() {
        setAnimatorScale(0f)
        show()
        row().performTouchInput { down(center) }
        assertTrue(sizes(30).all { it == 1f })
        row().performTouchInput { up() }
    }
}
