@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.xenostar.zapfast.core.designsystem.expressive

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.ToggleButtonShapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.xenostar.zapfast.core.designsystem.haptics.ZapHaptic
import com.xenostar.zapfast.core.designsystem.haptics.rememberZapHaptics
import com.xenostar.zapfast.core.designsystem.motion.ZapSpeed
import com.xenostar.zapfast.core.designsystem.motion.zapSpatial
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme
import kotlin.math.roundToInt

private const val WIDEN = 0.15f
private val OptionHeight = 56.dp
private val OptionPadding = 8.dp

/**
 * A connected group of [count] options, one selected (DESIGN §7, §8 "Filters": the Link tabs), 56 dp tall; the selected
 * one is fully round. While one is pressed it widens and its neighbours make room, as far as their labels allow (spec
 * 023, question 7). A tap on another option plays Segment tick. [option] draws each option's content.
 */
@Composable
fun ZapButtonGroup(
    count: Int,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    option: @Composable RowScope.(Int) -> Unit
) {
    val haptics = rememberZapHaptics()
    val sources = remember(count) { List(count) { MutableInteractionSource() } }
    val grow = sources.map { widening(it) }
    Layout(
        modifier = modifier,
        content = {
            for (index in 0 until count) {
                ToggleButton(
                    checked = index == selected,
                    onCheckedChange = {
                        if (index != selected) haptics(ZapHaptic.SegmentTick)
                        onSelect(index)
                    },
                    shapes = optionShapes(index, count, checked = index == selected),
                    contentPadding = PaddingValues(OptionPadding),
                    interactionSource = sources[index]
                ) { option(index) }
            }
        }
    ) { measurables, constraints ->
        val gap = ButtonGroupDefaults.ConnectedSpaceBetween.roundToPx()
        val needs = measurables.map { it.maxIntrinsicWidth(Constraints.Infinity) }
        val gaps = gap * (count - 1)
        val width = if (constraints.hasBoundedWidth) constraints.maxWidth else needs.max() * count + gaps
        val widths = optionWidths((width - gaps).toFloat() / count, needs, grow.map { it.value })
        // Each option's edges are rounded from the running sum, so the group always fills its width exactly.
        val starts = widths.runningFold(0f) { sum, next -> sum + next }.map { it.roundToInt() }
        val exact = List(count) { starts[it + 1] - starts[it] }
        val tallest = measurables.mapIndexed { index, option -> option.maxIntrinsicHeight(exact[index]) }.max()
        val height = constraints.constrainHeight(maxOf(tallest, OptionHeight.roundToPx()))
        val placeables = measurables.mapIndexed { index, option ->
            option.measure(Constraints.fixed(exact[index], height))
        }
        layout(width, height) {
            placeables.forEachIndexed { index, option -> option.placeRelative(starts[index] + gap * index, 0) }
        }
    }
}

private fun Constraints.constrainHeight(height: Int) = height.coerceIn(minHeight, maxHeight)

/** 0 → 1 while [source] is pressed, on the fast spring; always 0 under reduced motion. */
@Composable
private fun widening(source: MutableInteractionSource): State<Float> {
    val pressed by source.collectIsPressedAsState()
    val target = if (pressed && !ZapTheme.state.reduceMotion) 1f else 0f
    return animateFloatAsState(target, zapSpatial(ZapSpeed.Fast), label = "widen")
}

/** The library's connected shapes, which spring at the fast speed; under reduced motion a press changes nothing. */
@Composable
private fun optionShapes(index: Int, count: Int, checked: Boolean): ToggleButtonShapes {
    val shapes =
        when (index) {
            0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
            count - 1 -> ButtonGroupDefaults.connectedTrailingButtonShapes()
            else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
        }
    if (!ZapTheme.state.reduceMotion) return shapes
    return shapes.copy(pressedShape = if (checked) shapes.checkedShape else shapes.shape)
}

/**
 * Each option's width: [base], plus what a pressed one gains ([grow] 0..1 of 15 %) and its neighbours lose in equal
 * shares. No option gets narrower than its [needs], so no label is cut.
 */
internal fun optionWidths(base: Float, needs: List<Int>, grow: List<Float>): List<Float> {
    val widths = MutableList(needs.size) { base }
    for (index in needs.indices) {
        val neighbours = listOf(index - 1, index + 1).filter { it in needs.indices }
        if (grow[index] <= 0f || neighbours.isEmpty()) continue
        val room = neighbours.minOf { widths[it] - needs[it] }.coerceAtLeast(0f) * neighbours.size
        val gain = (grow[index] * WIDEN * base).coerceAtMost(room)
        widths[index] += gain
        neighbours.forEach { widths[it] -= gain / neighbours.size }
    }
    return widths
}
