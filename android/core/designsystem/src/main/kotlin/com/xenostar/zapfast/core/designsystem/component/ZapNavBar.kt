package com.xenostar.zapfast.core.designsystem.component

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.xenostar.zapfast.core.designsystem.generated.ZapIcon
import com.xenostar.zapfast.core.designsystem.haptics.ZapHaptic
import com.xenostar.zapfast.core.designsystem.haptics.rememberZapHaptics
import com.xenostar.zapfast.core.designsystem.icons.painter
import com.xenostar.zapfast.core.designsystem.motion.ZapSpeed
import com.xenostar.zapfast.core.designsystem.motion.zapSpatial
import com.xenostar.zapfast.core.designsystem.shape.ZapFull
import com.xenostar.zapfast.core.designsystem.theme.contrastBorder

/** One destination of the floating nav bar: an icon, a label, and an optional badge text (the caller's). */
data class ZapNavItem(val icon: ZapIcon, val label: String, val badge: String? = null)

private const val SCROLL_SLOP = 1f
private val BarHeight = 80.dp
private val SideInset = 12.dp
private val BottomGap = 16.dp
private val IndicatorHeight = 32.dp
private val IndicatorWidth = 64.dp
private val IndicatorWidthSelected = 72.dp
private val BarElevation = 3.dp

/**
 * Whether the nav bar is out of the way. The caller adds [connection] to its scrolling content
 * (`Modifier.nestedScroll`):
 * scrolling the content down hides the bar, scrolling up or reaching the top shows it (DESIGN §8).
 */
@Stable
class ZapNavBarState(initiallyHidden: Boolean = false) {
    var hidden by mutableStateOf(initiallyHidden)

    val connection: NestedScrollConnection =
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (available.y < -SCROLL_SLOP) {
                    hidden = true
                } else if (available.y > SCROLL_SLOP) {
                    hidden = false
                }
                return Offset.Zero
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                // Left over after the content scrolled up: it is at its top.
                if (available.y > 0f) hidden = false
                return Offset.Zero
            }
        }
}

@Composable
fun rememberZapNavBarState(): ZapNavBarState = remember { ZapNavBarState() }

/**
 * The floating nav bar (DESIGN §6, §8, TRD §8.6): a detached `surfaceContainer` surface holding ZapFast's own
 * items in equal shares, whose indicator stretches from 64 to 72 dp when selected. A tap on another item plays Segment
 * tick.
 */
@Composable
fun ZapNavBar(
    items: List<ZapNavItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    state: ZapNavBarState = rememberZapNavBarState()
) {
    val navInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val offset by animateDpAsState(
        if (state.hidden) BarHeight + BottomGap + navInset else 0.dp,
        zapSpatial(),
        label = "nav bar offset"
    )
    Surface(
        modifier
            .graphicsLayer { translationY = offset.toPx() }
            .testTag(NAV_BAR_TAG)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(start = SideInset, end = SideInset, bottom = BottomGap)
            .fillMaxWidth()
            .height(BarHeight),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = BarElevation,
        shadowElevation = BarElevation,
        border = contrastBorder()
    ) {
        // ZapFast's own items in equal shares: Material's ShortNavigationBar lays out only its own items, whose
        // indicator size is fixed (spec 005, Concerns).
        Row(Modifier.fillMaxSize()) {
            items.forEachIndexed { index, item ->
                ZapNavItemView(
                    item,
                    index,
                    selected = index == selectedIndex,
                    onClick = { onSelect(index) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

internal const val NAV_BAR_TAG = "zap-nav-bar"

internal fun navIndicatorTag(index: Int) = "zap-nav-indicator-$index"

@Composable
private fun ZapNavItemView(
    item: ZapNavItem,
    index: Int,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val haptics = rememberZapHaptics()
    val width by animateDpAsState(
        if (selected) IndicatorWidthSelected else IndicatorWidth,
        zapSpatial(ZapSpeed.Fast),
        label = "nav indicator"
    )
    Column(
        modifier
            .fillMaxHeight()
            .selectable(selected = selected, role = Role.Tab) {
                if (!selected) haptics(ZapHaptic.SegmentTick)
                onClick()
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            Modifier
                .testTag(navIndicatorTag(index))
                .size(width, IndicatorHeight),
            contentAlignment = Alignment.Center
        ) {
            // The indicator is a clipped layer of its own, so the badge can reach past its edge.
            Box(
                Modifier
                    .matchParentSize()
                    .clip(ZapFull)
                    .background(if (selected) colors.secondaryContainer else Color.Transparent)
            )
            BadgedBox(
                badge = {
                    item.badge?.let { Badge(containerColor = colors.error, contentColor = colors.onError) { Text(it) } }
                }
            ) {
                Icon(
                    item.icon.painter(filled = selected),
                    contentDescription = null,
                    tint = if (selected) colors.onSecondaryContainer else colors.onSurfaceVariant
                )
            }
        }
        Text(
            item.label,
            modifier = Modifier.padding(top = 4.dp),
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) colors.onSurface else colors.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
