// The row and what it is told belong together; the file is named for the row.
@file:Suppress("MatchingDeclarationName")

package com.xenostar.zapfast.feature.conversation

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.xenostar.zapfast.core.designsystem.haptics.ZapHaptic
import com.xenostar.zapfast.core.designsystem.haptics.rememberZapHaptics

/** The list's padding at its sides, which a selected row's tint crosses. */
private val ListInset = 8.dp

/** A selected row's tint (DESIGN ConvSelect). */
private const val PICKED_ALPHA = 0.18f

/** How a row stands to the selection. */
internal class Picking(val selecting: Boolean, val picked: Boolean, val pointedOut: Boolean, val onToggle: () -> Unit)

/**
 * A row while selecting (plan 022): tinted across the whole width when [picked], and under a layer that takes every tap
 * as selecting, so nothing in a bubble opens; on a message that cannot be selected the tap does nothing. The list still
 * scrolls.
 */
@Composable
internal fun Selectable(
    item: ConvItem,
    selecting: Boolean,
    picked: Boolean,
    onToggle: (String) -> Boolean,
    modifier: Modifier,
    content: @Composable () -> Unit
) {
    val tint = MaterialTheme.colorScheme.primary.copy(alpha = PICKED_ALPHA)
    val beyond = with(LocalDensity.current) { ListInset.toPx() }
    Box(
        modifier.fillMaxWidth().drawBehind {
            if (picked) drawRect(tint, Offset(-beyond, 0f), Size(size.width + 2 * beyond, size.height))
        }
    ) {
        content()
        if (selecting && (item is ConvItem.Bubble || item is ConvItem.Upload)) {
            val haptics = rememberZapHaptics()
            val toggle = { if (item.pickId?.let(onToggle) == true) haptics(ZapHaptic.SegmentTick) }
            Box(
                Modifier
                    .matchParentSize()
                    // Before the taps, or TalkBack would find a button without a name: the bubble has the action.
                    .clearAndSetSemantics {}
                    .combinedClickable(
                        interactionSource = null,
                        indication = null,
                        hapticFeedbackEnabled = false,
                        onLongClick = toggle,
                        onClick = toggle
                    )
            )
        }
    }
}
