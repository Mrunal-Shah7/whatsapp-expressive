@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.xenostar.zapfast.core.designsystem.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.xenostar.zapfast.core.designsystem.haptics.ZapHaptic
import com.xenostar.zapfast.core.designsystem.haptics.rememberZapHaptics

private val AvatarSize = 40.dp
private val RowHeight = 64.dp

/** One person's reaction. [hint] stands under the name; [onClick] makes the row a button. */
class ReactionRow(
    val id: String,
    val name: String,
    val emoji: String,
    val hint: String? = null,
    val onClick: (() -> Unit)? = null
)

/**
 * Who reacted to a message (change 022): a tab for all and one for each emoji, most used first, and a row a person, in
 * the order given. [allLabel] names the first tab. A tab whose last reaction goes gives way to the first.
 */
@Composable
fun ReactionsSheet(title: String, allLabel: String, rows: List<ReactionRow>, onDismiss: () -> Unit) {
    val counts = rows.groupingBy { it.emoji }.eachCount().entries.sortedByDescending { it.value }
    var picked by rememberSaveable { mutableStateOf<String?>(null) }
    val shown = picked?.takeIf { one -> counts.any { it.key == one } }
    ZapSheet(onDismiss) {
        Text(
            title,
            Modifier.padding(horizontal = 24.dp).semantics { heading() },
            style = MaterialTheme.typography.headlineSmall
        )
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Tab("$allLabel ${rows.size}", shown == null) { picked = null }
            counts.forEach { (emoji, count) -> Tab("$emoji $count", shown == emoji) { picked = emoji } }
        }
        rows.filter { shown == null || it.emoji == shown }.forEach { Person(it) }
    }
}

@Composable
private fun Tab(label: String, selected: Boolean, onSelect: () -> Unit) {
    val haptics = rememberZapHaptics()
    ToggleButton(
        checked = selected,
        onCheckedChange = {
            if (!selected) haptics(ZapHaptic.SegmentTick)
            onSelect()
        }
    ) { Text(label) }
}

@Composable
private fun Person(row: ReactionRow) {
    Row(
        Modifier
            .fillMaxWidth()
            .then(row.onClick?.let { Modifier.clickable(onClick = it) } ?: Modifier)
            .semantics(mergeDescendants = true) {}
            .heightIn(min = RowHeight)
            .padding(horizontal = 24.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ShapeAvatar(row.id, row.name, AvatarSize)
        Column(Modifier.weight(1f)) {
            Text(
                row.name,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            row.hint?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Text(row.emoji, style = MaterialTheme.typography.titleLarge)
    }
}
