@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.xenostar.zapfast.core.designsystem.expressive

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.xenostar.zapfast.core.designsystem.component.ShapeAvatar

private val AvatarSize = 40.dp

/** A person or a fact in a segmented list, with its time; [avatar] is the id the avatar is drawn for. */
class SegmentRow(val name: String, val trailing: String, val avatar: String? = null)

/**
 * A segmented list of rows that do nothing (DESIGN §6; change 022's message info). Material's own segmented item is
 * always a button, so this puts its shapes and its gap on a plain one.
 */
@Composable
fun SegmentedRows(rows: List<SegmentRow>, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
        rows.forEachIndexed { index, row ->
            ListItem(
                headlineContent = { Text(row.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                modifier =
                    Modifier
                        .clip(ListItemDefaults.segmentedShapes(index, rows.size).shape)
                        .semantics(mergeDescendants = true) {},
                leadingContent = row.avatar?.let { id -> { ShapeAvatar(id, row.name, AvatarSize) } },
                trailingContent = {
                    Text(row.trailing, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                },
                colors = ListItemDefaults.colors(containerColor = colors.surfaceContainer)
            )
        }
    }
}
