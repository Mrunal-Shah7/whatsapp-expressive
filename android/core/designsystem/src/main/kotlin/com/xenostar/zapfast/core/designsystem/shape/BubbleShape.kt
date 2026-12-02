package com.xenostar.zapfast.core.designsystem.shape

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Where a message sits in a run of consecutive messages from one sender (DESIGN §5.2). */
enum class BubblePosition { Single, First, Middle, Last }

internal data class BubbleCorners(val topStart: Dp, val topEnd: Dp, val bottomEnd: Dp, val bottomStart: Dp)

private val Round = 20.dp
private val Tight = 6.dp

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

/** The bubble's shape; start and end follow the layout direction, so right-to-left mirrors it. */
fun bubbleShape(position: BubblePosition, outgoing: Boolean): Shape {
    val c = bubbleCorners(position, outgoing)
    return RoundedCornerShape(c.topStart, c.topEnd, c.bottomEnd, c.bottomStart)
}
