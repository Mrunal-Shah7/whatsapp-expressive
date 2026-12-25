@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)

package com.xenostar.zapfast.core.designsystem.expressive

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.xenostar.zapfast.core.designsystem.generated.ZapIcon
import com.xenostar.zapfast.core.designsystem.theme.contrastOutline

private val FilledRadius = 16.dp
private val Lift = 6.dp

/** What is dimmed is shown at this share of its colour, as a disabled button is; it may still take a tap. */
const val DIMMED_ALPHA = 0.38f

/** A button of [ZapSelectionToolbar]. [filled] marks the one that stands out; [dimmed] one that cannot work now. */
class ToolbarItem(
    val icon: ZapIcon,
    val label: String,
    val filled: Boolean = false,
    val dimmed: Boolean = false,
    val iconFilled: Boolean = false,
    val onClick: () -> Unit
)

/**
 * The floating toolbar of a selection (DESIGN §6, §8 "Selection toolbar"): icons only, at every text size, each with
 * its word as a tooltip and for TalkBack. A dimmed button still takes the tap, so the caller can say why nothing comes
 * of it.
 */
@Composable
fun ZapSelectionToolbar(items: List<ToolbarItem>, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    HorizontalFloatingToolbar(
        expanded = true,
        modifier = modifier.contrastOutline(FloatingToolbarDefaults.ContainerShape),
        colors = FloatingToolbarDefaults.vibrantFloatingToolbarColors(),
        contentPadding = PaddingValues(8.dp),
        expandedShadowElevation = Lift
    ) {
        // Six buttons are wider than the smallest screens (change 022): there they scroll.
        Row(Modifier.horizontalScroll(rememberScrollState())) {
            items.forEach { item ->
                TooltipBox(
                    positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Above),
                    tooltip = { PlainTooltip { Text(item.label) } },
                    state = rememberTooltipState()
                ) {
                    val tint = if (item.filled) colors.onPrimary else colors.onPrimaryContainer
                    ZapIconButton(
                        item.icon,
                        item.label,
                        item.onClick,
                        tint = if (item.dimmed) tint.copy(alpha = DIMMED_ALPHA) else tint,
                        container = if (item.filled) colors.primary else Color.Transparent,
                        rest = if (item.filled) FilledRadius else null,
                        filledIcon = item.iconFilled
                    )
                }
            }
        }
    }
}
