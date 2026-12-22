package com.xenostar.zapfast.core.designsystem.component

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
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
private const val SETTLED = 2_000L

/** AC-3 and AC-9 (spec 025): the pill pops from 60 % at the fast speed, once each time its count rises. */
@RunWith(AndroidJUnit4::class)
class ReactionPopTest {
    @get:Rule
    val rule = createComposeRule()

    private val motion = RecordingMotion()
    private var pops by mutableIntStateOf(0)
    private var full = 0f

    @After
    fun restore() = setAnimatorScale(1f)

    private fun height() = rule.onNodeWithText("2").fetchSemanticsNode().boundsInRoot.height

    /** How large the pill is drawn, 1 being full. */
    private fun scale() = height() / full

    private fun frames(n: Int) = List(n) {
        rule.mainClock.advanceTimeBy(FRAME)
        scale()
    }

    private fun show() {
        rule.mainClock.autoAdvance = false
        rule.setContent { RecordingTheme(motion) { ReactionPill(listOf("A"), "2", pops = pops) } }
        rule.mainClock.advanceTimeBy(SETTLED)
        full = height()
    }

    @Test
    fun eachRiseOfTheCountPops() {
        show()
        repeat(2) {
            pops++
            val seen = frames(6)
            assertTrue("$seen", seen.min() in 0.55f..0.75f)
            rule.mainClock.advanceTimeBy(SETTLED)
            assertEquals(1f, scale(), 0.01f)
        }
        assertEquals(setOf("fast"), motion.asked)
    }

    /** The first reaction brings the pill, which starts small. */
    @Test
    fun aPillThatAppearsWithItsReactionPops() {
        pops = 1
        rule.mainClock.autoAdvance = false
        rule.setContent { RecordingTheme(motion) { ReactionPill(listOf("A"), "2", pops = pops) } }
        val first = height()
        rule.mainClock.advanceTimeBy(SETTLED)
        full = height()
        assertEquals(0.6f, first / full, 0.02f)
    }

    /** The count starts again when the chat comes back on screen (plan 025): no pop then, and the next one pops. */
    @Test
    fun aCountThatFallsIsSilentAndTheNextRisePops() {
        pops = 3
        show()
        pops = 0
        assertTrue(frames(6).all { it > 0.99f })
        pops = 1
        assertTrue(frames(6).min() < 0.75f)
    }

    @Test
    fun aChangeDuringAPopDoesNotStartItAgain() {
        show()
        pops++
        frames(5)
        val before = scale()
        pops++
        val after = frames(4)
        assertTrue("$before then $after", before > 0.65f && after.all { it >= before - 0.01f })
        rule.mainClock.advanceTimeBy(SETTLED)
        assertEquals(1f, scale(), 0.01f)
    }

    @Test
    fun reducedMotionNeverPops() {
        setAnimatorScale(0f)
        show()
        pops++
        assertTrue(frames(6).all { it > 0.99f })
    }

    @Test
    fun switchingToReducedMotionEndsAPop() {
        show()
        pops++
        frames(4)
        setAnimatorScale(0f)
        frames(3)
        assertTrue(frames(4).all { it > 0.99f })
    }
}
