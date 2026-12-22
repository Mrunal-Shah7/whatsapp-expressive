@file:Suppress("MatchingDeclarationName")

package com.xenostar.zapfast.core.designsystem.type

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.lerp
import androidx.compose.ui.util.lerp
import kotlin.math.roundToInt

/** Roboto Flex's three axes for one letter shape. */
internal data class LetterShape(val weight: Int, val width: Float, val opsz: Float)

/** `ZapType.screenTitle`'s and `titleLarge`'s (DESIGN §4). */
internal val ExpandedLetters = LetterShape(760, 128f, 72f)
internal val CollapsedLetters = LetterShape(560, 105f, 24f)

/** Each step is about 3 units of weight. Roboto Flex keeps a font family per shape, so frames share these few. */
private const val STEPS = 64

/**
 * Whether a collapsing title changes its letters smoothly. Only for change 023's comparison on the phone: it goes once
 * one of the two is chosen.
 */
val LocalZapSmoothTitle = staticCompositionLocalOf { true }

/**
 * The letters at [fraction] of a collapse: [smooth], every axis moves in step; otherwise the switch, which keeps the
 * expanded letters until the title is fully collapsed.
 */
internal fun collapsingLetters(fraction: Float, smooth: Boolean): LetterShape {
    if (!smooth) return if (fraction < 1f) ExpandedLetters else CollapsedLetters
    val step = (fraction * STEPS).roundToInt().toFloat() / STEPS
    return LetterShape(
        lerp(ExpandedLetters.weight.toFloat(), CollapsedLetters.weight.toFloat(), step).roundToInt(),
        lerp(ExpandedLetters.width, CollapsedLetters.width, step),
        lerp(ExpandedLetters.opsz, CollapsedLetters.opsz, step)
    )
}

/**
 * The title between [from] (expanded) and [to] (collapsed): its size follows [fraction], its letters the rule above.
 */
internal fun collapsingTitle(from: TextStyle, to: TextStyle, fraction: Float, smooth: Boolean): TextStyle {
    val letters = collapsingLetters(fraction, smooth)
    return lerp(from, to, fraction).copy(
        fontWeight = FontWeight(letters.weight),
        fontFamily = robotoFlex(letters.weight, letters.width, letters.opsz)
    )
}
