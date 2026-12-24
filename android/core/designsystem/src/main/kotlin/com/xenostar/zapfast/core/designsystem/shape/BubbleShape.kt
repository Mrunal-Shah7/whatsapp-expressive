package com.xenostar.zapfast.core.designsystem.shape

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp

/** Where a message sits in a run of consecutive messages from one sender (DESIGN §5.2). */
enum class BubblePosition { Single, First, Middle, Last }

internal data class BubbleCorners(val topStart: Dp, val topEnd: Dp, val bottomEnd: Dp, val bottomStart: Dp)

private val Round = 20.dp
private val Tight = 6.dp

/** Where the corners go when a message is pointed out (change 022). */
private val Pointed = 28.dp

/** DESIGN §5.2: 20 dp, with the sender's-side corners that face a neighbour at 6 dp. */
internal fun bubbleCorners(position: BubblePosition, outgoing: Boolean): BubbleCorners {
    val top = if (position == BubblePosition.Middle || position == BubblePosition.Last) Tight else Round
    val bottom = if (position == BubblePosition.First || position == BubblePosition.Middle) Tight else Round
    return if (outgoing) {
        BubbleCorners(topStart = Round, topEnd = top, bottomEnd = bottom, bottomStart = Round)
    } else {
        BubbleCorners(topStart = top, topEnd = Round, bottomEnd = Round, bottomStart = bottom)
    }
}

/**
 * The bubble's shape; start and end follow the layout direction, so right-to-left mirrors it. [pulse] rounds all its
 * corners alike, from 0 to 1.
 */
fun bubbleShape(position: BubblePosition, outgoing: Boolean, pulse: Float = 0f): Shape {
    val c = bubbleCorners(position, outgoing)
    fun Dp.pulsed() = if (pulse == 0f) this else lerp(this, Pointed, pulse).coerceAtLeast(0.dp)
    return RoundedCornerShape(c.topStart.pulsed(), c.topEnd.pulsed(), c.bottomEnd.pulsed(), c.bottomStart.pulsed())
}
