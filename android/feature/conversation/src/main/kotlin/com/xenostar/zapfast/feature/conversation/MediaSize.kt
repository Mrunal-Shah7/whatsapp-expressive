package com.xenostar.zapfast.feature.conversation

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize

private const val MIN_RATIO = 0.5f
private const val MAX_RATIO = 1.25f

/**
 * A photo's or video's drawn size in its bubble (spec 019, "Bubbles"): the bubble's width, and its height from the
 * proportions, kept between half and one and a quarter of the width; square when they are unknown.
 */
fun mediaSize(width: Int?, height: Int?, maxWidth: Dp): DpSize {
    val w = width?.takeIf { it > 0 }
    val h = height?.takeIf { it > 0 }
    val ratio = if (w == null || h == null) 1f else (h.toFloat() / w).coerceIn(MIN_RATIO, MAX_RATIO)
    return DpSize(maxWidth, maxWidth * ratio)
}
