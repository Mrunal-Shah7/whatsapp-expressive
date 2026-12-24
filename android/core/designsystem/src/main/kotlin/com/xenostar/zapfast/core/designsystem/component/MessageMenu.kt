// The menu and its item type belong together; the file is named for the menu.
@file:Suppress("MatchingDeclarationName")

package com.xenostar.zapfast.core.designsystem.component

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.unit.dp
import com.xenostar.zapfast.core.designsystem.expressive.DIMMED_ALPHA
import com.xenostar.zapfast.core.designsystem.generated.ZapIcon
import com.xenostar.zapfast.core.designsystem.icons.painter
import com.xenostar.zapfast.core.designsystem.theme.contrastBorder

/** One action of [MessageMenu]. [dimmed], it looks unavailable but still takes the tap, which says why. */
class MenuItem(val label: String, val icon: ZapIcon, val dimmed: Boolean = false, val onClick: () -> Unit)

/**
 * The overflow menu of a selection bar (change 022; until then a message's long-press menu, change 018), on the
 * container colour with rounded corners. Choosing an item closes the menu first.
 */
@Composable
fun MessageMenu(expanded: Boolean, onDismiss: () -> Unit, items: List<MenuItem>, modifier: Modifier = Modifier) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = contrastBorder()
    ) {
        items.forEach { item ->
            val look = if (item.dimmed) Modifier.alpha(DIMMED_ALPHA) else Modifier
            DropdownMenuItem(
                text = { Text(item.label, look, style = MaterialTheme.typography.bodyLarge) },
                leadingIcon = { Icon(item.icon.painter(), contentDescription = null, look) },
                onClick = {
                    onDismiss()
                    item.onClick()
                }
            )
        }
    }
}
