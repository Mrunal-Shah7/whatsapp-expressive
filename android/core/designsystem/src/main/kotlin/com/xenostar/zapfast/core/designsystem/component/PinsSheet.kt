// The sheet and its rows belong together; the file is named for the sheet.
@file:Suppress("MatchingDeclarationName")

package com.xenostar.zapfast.core.designsystem.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** A pinned message in the list: its words, and under them who sent it and when it was pinned. */
class PinRow(val id: String, val text: String, val detail: String)

/** Every pinned message of a chat, newest first (change 022); a tap goes to one. */
@Composable
fun PinsSheet(title: String, rows: List<PinRow>, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    ZapSheet(onDismiss) {
        Text(
            title,
            Modifier.padding(start = 24.dp, end = 24.dp, bottom = 8.dp).semantics { heading() },
            style = MaterialTheme.typography.headlineSmall
        )
        rows.forEach { row ->
            Column(
                Modifier
                    .fillMaxWidth()
                    .clickable { onPick(row.id) }
                    .heightIn(min = 64.dp)
                    .padding(horizontal = 24.dp, vertical = 10.dp)
            ) {
                Text(
                    row.text,
                    style = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Content),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    row.detail,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
