package com.xenostar.zapfast.core.designsystem.type

import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

private val fractions = listOf(0f, 0.25f, 0.5f, 0.75f, 1f)

/** AC-11 (spec 023): the collapsing title's letters, smooth and switched. */
class CollapsingTitleTest {
    @Test
    fun smoothLettersMoveInStep() = assertEquals(
        listOf(
            LetterShape(760, 128f, 72f),
            LetterShape(710, 122.25f, 60f),
            LetterShape(660, 116.5f, 48f),
            LetterShape(610, 110.75f, 36f),
            LetterShape(560, 105f, 24f)
        ),
        fractions.map { collapsingLetters(it, smooth = true) }
    )

    /** No jump: a hundredth of the way never moves the weight by more than two steps. */
    @Test
    fun smoothLettersNeverJump() {
        val weights = (0..100).map { collapsingLetters(it / 100f, smooth = true).weight }
        assertTrue(weights.zipWithNext().all { (a, b) -> a - b in 0..7 })
        assertTrue(weights.toSet().size <= 65)
    }

    @Test
    fun theSwitchChangesOnlyAtTheEnd() = assertEquals(
        List(4) { ExpandedLetters } + CollapsedLetters,
        fractions.map { collapsingLetters(it, smooth = false) }
    )

    @Test
    fun theSizeFollowsTheFingerEitherWay() {
        for (smooth in listOf(true, false)) {
            val style = collapsingTitle(ZapType.screenTitle, ZapTypography.titleLarge, 0.5f, smooth)
            assertEquals(33.sp, style.fontSize)
            assertEquals(38.sp, style.lineHeight)
        }
    }

    /** At its ends the title is exactly the two styles. */
    @Test
    fun theEndsAreTheDesignsStyles() {
        val start = collapsingTitle(ZapType.screenTitle, ZapTypography.titleLarge, 0f, smooth = true)
        val end = collapsingTitle(ZapType.screenTitle, ZapTypography.titleLarge, 1f, smooth = true)
        assertSame(ZapType.screenTitle.fontFamily, start.fontFamily)
        assertSame(ZapTypography.titleLarge.fontFamily, end.fontFamily)
        assertEquals(FontWeight(560), end.fontWeight)
    }
}
