package com.xenostar.zapfast.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.unit.dp
import com.xenostar.zapfast.core.designsystem.expressive.DIMMED_ALPHA
import com.xenostar.zapfast.core.designsystem.theme.contrastBorder

private val TouchSize = 48.dp
private val CellSize = 40.dp
private val EmojiSize = 24.dp
private val Lift = 6.dp
private const val ROUND = 50

/**
 * The quick reactions over a selected message (DESIGN §8 "Quick reaction bar"): one [emoji] a cell, the owner's
 * [current] one on a circle. It scrolls sideways when it does not fit. [label] gives a cell's words for TalkBack, which
 * speaks an emoji by its name; [dimmed] cells still take the tap.
 */
@Composable
fun QuickReactionBar(
    emoji: List<String>,
    current: String?,
    label: @Composable (emoji: String, isCurrent: Boolean) -> String,
    onPick: (String) -> Unit,
    modifier: Modifier = Modifier,
    dimmed: Boolean = false
) {
    Surface(
        modifier,
        shape = RoundedCornerShape(ROUND),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shadowElevation = Lift,
        border = contrastBorder()
    ) {
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(4.dp)) {
            emoji.forEach { one -> Cell(one, one == current, label(one, one == current), dimmed) { onPick(one) } }
        }
    }
}

@Composable
private fun Cell(emoji: String, isCurrent: Boolean, label: String, dimmed: Boolean, onClick: () -> Unit) {
    // The bar keeps its size at any text size: an emoji is a picture here.
    val size = with(LocalDensity.current) { EmojiSize.toSp() }
    Box(
        Modifier
            .size(TouchSize)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .clearAndSetSemantics {
                contentDescription = label
                role = Role.Button
                selected = isCurrent
                onClick {
                    onClick()
                    true
                }
            },
        contentAlignment = Alignment.Center
    ) {
        val circle = if (isCurrent) MaterialTheme.colorScheme.secondaryContainer else null
        Box(
            Modifier.size(CellSize).then(if (circle != null) Modifier.background(circle, CircleShape) else Modifier),
            contentAlignment = Alignment.Center
        ) {
            Text(emoji, Modifier.alpha(if (dimmed) DIMMED_ALPHA else 1f), fontSize = size)
        }
    }
}
