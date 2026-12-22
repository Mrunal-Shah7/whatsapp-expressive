package com.xenostar.zapfast.core.designsystem.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

private val LineWidth = 1.dp

/** The top corners of Material's bottom sheet. */
private val SheetRadius = 28.dp
private const val QUARTER = 90f
private const val LEFT = 180f
private const val TOP = 270f

/**
 * The line round a floating surface when the phone's contrast is raised (DESIGN §3.5), for parts that take a border;
 * null at standard contrast.
 */
@Composable
fun contrastBorder(): BorderStroke? =
    if (ZapTheme.state.raisedContrast) BorderStroke(LineWidth, MaterialTheme.colorScheme.outline) else null

/** [contrastBorder] for any other surface of [shape]. Drawn inside its edge: nothing moves. Put it before `clip`. */
@Composable
fun Modifier.contrastOutline(shape: Shape): Modifier = contrastBorder()?.let { border(it, shape) } ?: this

/**
 * The same line on a bottom sheet, drawn by its content, because a line on the sheet's own modifier would not move with
 * it: with [top], the top edge, its corners and the sides; without, the sides alone.
 */
@Composable
fun Modifier.contrastSheetEdge(top: Boolean): Modifier {
    if (!ZapTheme.state.raisedContrast) return this
    val color = MaterialTheme.colorScheme.outline
    return drawWithContent {
        drawContent()
        val line = LineWidth.toPx()
        val near = line / 2
        val far = size.width - near
        if (top) {
            val corner = SheetRadius.toPx() * 2 - line
            val path =
                Path().apply {
                    moveTo(near, size.height)
                    lineTo(near, near + corner / 2)
                    arcTo(Rect(near, near, near + corner, near + corner), LEFT, QUARTER, false)
                    lineTo(far - corner / 2, near)
                    arcTo(Rect(far - corner, near, far, near + corner), TOP, QUARTER, false)
                    lineTo(far, size.height)
                }
            drawPath(path, color, style = Stroke(line))
        } else {
            for (x in listOf(near, far)) drawLine(color, Offset(x, 0f), Offset(x, size.height), line)
        }
    }
}
