@file:OptIn(ExperimentalMaterial3Api::class)

package com.xenostar.zapfast.core.designsystem.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.lerp
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import com.xenostar.zapfast.core.designsystem.motion.zapSpatial
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme
import com.xenostar.zapfast.core.designsystem.type.ZapType
import com.xenostar.zapfast.core.designsystem.type.collapsingTitle

private val TitleStart = 20.dp
private val ExpandedTop = 8.dp
private val ExpandedTitleRow = 72.dp
private val ExpandedSubtitleRow = 32.dp
private val ExpandedBottom = 8.dp
private val CollapsedHeight = 64.dp
private val CollapsedTitleRow = 32.dp
private val CollapsedSubtitleRow = 20.dp
private val ExpandedIcon = 24.dp
private val CollapsedIcon = 16.dp

/**
 * The large title bar's scroll state: Material's exit-until-collapsed behaviour. The caller adds
 * [nestedScrollConnection] to its scrolling content; scrolling down shrinks the bar to its collapsed height and
 * scrolling back to the top grows it again (DESIGN §8, change 015).
 */
@Stable
class ZapLargeTitleBarState internal constructor(internal val behavior: TopAppBarScrollBehavior) {
    val nestedScrollConnection: NestedScrollConnection get() = behavior.nestedScrollConnection

    /** 0 when expanded, 1 when collapsed. */
    val collapsedFraction: Float
        get() {
            // The offset is read first, always: it is the observable state. The limit is a plain field, and returning
            // before reading the offset (while the limit is still unset) left the bar deaf to every later scroll.
            val offset = behavior.state.heightOffset
            val limit = behavior.state.heightOffsetLimit
            return if (limit == 0f || limit == -Float.MAX_VALUE) 0f else (offset / limit).coerceIn(0f, 1f)
        }

    /** Collapses the bar at once (for screenshots). */
    fun collapse() {
        behavior.state.heightOffset = behavior.state.heightOffsetLimit
    }
}

/** The bar's row heights: the design's, or a line of their text where large text needs more. */
private class TitleRows(
    val expandedTitle: Dp,
    val collapsedTitle: Dp,
    val expandedSubtitle: Dp,
    val collapsedSubtitle: Dp
)

@Composable
private fun titleRows(type: Typography): TitleRows = with(LocalDensity.current) {
    // Android grows large text by less than small text, and a line keeps its ratio to its text. So the line is worked
    // out from the grown text: the line height on its own would come out too short.
    fun row(design: Dp, style: TextStyle) =
        maxOf(design, style.fontSize.toDp() * (style.lineHeight.value / style.fontSize.value))
    TitleRows(
        row(ExpandedTitleRow, ZapType.screenTitle),
        row(CollapsedTitleRow, type.titleLarge),
        row(ExpandedSubtitleRow, type.bodyLarge),
        row(CollapsedSubtitleRow, type.bodySmall)
    )
}

/** Holds the last subtitle shown, outside the snapshot system: it is only read while drawing the fade-out. */
private class SubtitleHolder {
    var content: (@Composable (Dp) -> Unit)? = null
}

@Composable
fun rememberZapLargeTitleBarState(): ZapLargeTitleBarState {
    val behavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    return remember(behavior) { ZapLargeTitleBarState(behavior) }
}

/**
 * A top-level screen's title bar (DESIGN §8): expanded, the title in `ZapType.screenTitle` with an optional subtitle
 * row under it; collapsed, a 64 dp bar with the title in `titleLarge` and the subtitle under it in `bodySmall`. Sizes
 * and positions move with the collapse; the subtitle fades in and out with its space. [subtitle] gets the icon size
 * to draw its leading icon or indicator at. The title's letters change smoothly with its size; under reduced motion
 * they switch once it is collapsed.
 */
@Composable
fun ZapLargeTitleBar(
    title: String,
    state: ZapLargeTitleBarState,
    modifier: Modifier = Modifier,
    subtitle: (@Composable (iconSize: Dp) -> Unit)? = null
) {
    // The subtitle fades and closes its space when it goes (instant under reduced motion); the last one shown is
    // drawn while it fades out.
    val lastSubtitle = remember { SubtitleHolder() }
    if (subtitle != null) lastSubtitle.content = subtitle
    val present by animateFloatAsState(if (subtitle != null) 1f else 0f, zapSpatial(), label = "subtitle")
    val shownSubtitle = if (present > 0f) subtitle ?: lastSubtitle.content else null
    val type = MaterialTheme.typography
    val rows = titleRows(type)
    val collapsedHeight = maxOf(CollapsedHeight, rows.collapsedTitle + rows.collapsedSubtitle * present)
    // Never below 0: with large text the rows fill the bar, and rounding can leave a hair less than nothing.
    val spare = collapsedHeight - rows.collapsedTitle - rows.collapsedSubtitle * present
    val collapsedTop = spare.coerceAtLeast(0.dp) / 2
    val expandedHeight = ExpandedTop + rows.expandedTitle + rows.expandedSubtitle * present + ExpandedBottom
    val limit = with(LocalDensity.current) { (collapsedHeight - expandedHeight).toPx() }
    SideEffect {
        val barState = state.behavior.state
        if (barState.heightOffsetLimit != limit) {
            barState.heightOffsetLimit = limit
            barState.heightOffset = barState.heightOffset.coerceIn(limit, 0f)
        }
    }
    val fraction = state.collapsedFraction
    val smooth = !ZapTheme.state.reduceMotion
    val colors = MaterialTheme.colorScheme
    Column(
        modifier
            .fillMaxWidth()
            .background(colors.background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .height(lerp(expandedHeight, collapsedHeight, fraction))
            .clipToBounds()
            .padding(start = TitleStart, end = TitleStart, top = lerp(ExpandedTop, collapsedTop, fraction))
    ) {
        Box(
            Modifier.height(lerp(rows.expandedTitle, rows.collapsedTitle, fraction)),
            contentAlignment = Alignment.CenterStart
        ) {
            Text(
                title,
                style = collapsingTitle(ZapType.screenTitle, type.titleLarge, fraction, smooth),
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (shownSubtitle != null) {
            Box(
                Modifier
                    .height(lerp(rows.expandedSubtitle, rows.collapsedSubtitle, fraction) * present)
                    .graphicsLayer { alpha = present },
                contentAlignment = Alignment.CenterStart
            ) {
                CompositionLocalProvider(LocalContentColor provides colors.onSurfaceVariant) {
                    ProvideTextStyle(
                        lerp(type.bodyLarge, type.bodySmall, fraction)
                    ) {
                        shownSubtitle(lerp(ExpandedIcon, CollapsedIcon, fraction))
                    }
                }
            }
        }
    }
}
