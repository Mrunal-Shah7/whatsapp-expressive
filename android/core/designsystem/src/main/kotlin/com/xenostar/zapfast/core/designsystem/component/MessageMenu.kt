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
import androidx.compose.ui.unit.dp
import com.xenostar.zapfast.core.designsystem.generated.ZapIcon
import com.xenostar.zapfast.core.designsystem.icons.painter
import com.xenostar.zapfast.core.designsystem.theme.contrastBorder

/** One action of [MessageMenu]. */
class MenuItem(val label: String, val icon: ZapIcon, val onClick: () -> Unit)

/**
 * A message's actions after a long press (change 018: Reply, and Edit for an editable own message), as a menu on the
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
            DropdownMenuItem(
                text = { Text(item.label, style = MaterialTheme.typography.bodyLarge) },
                leadingIcon = { Icon(item.icon.painter(), contentDescription = null) },
                onClick = {
                    onDismiss()
                    item.onClick()
                }
            )
        }
    }
}
