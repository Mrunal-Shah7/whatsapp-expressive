// The dialog and its answers belong together; the file is named for the dialog.
@file:Suppress("MatchingDeclarationName")

package com.xenostar.zapfast.core.designsystem.component

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.style.TextAlign
import com.xenostar.zapfast.core.designsystem.expressive.ZapButton
import com.xenostar.zapfast.core.designsystem.expressive.ZapButtonStyle

/** One answer of a [ChoiceDialog]. */
class Choice(val label: String, val onClick: () -> Unit)

/** A question with its answers under each other, the way out last (change 022: "Delete message?"). */
@Composable
fun ChoiceDialog(title: String, choices: List<Choice>, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = MaterialTheme.typography.headlineSmall) },
        confirmButton = {
            Column(horizontalAlignment = Alignment.End) {
                choices.forEach { choice ->
                    ZapButton(choice.onClick, style = ZapButtonStyle.Text) {
                        Text(choice.label, textAlign = TextAlign.End)
                    }
                }
            }
        }
    )
}
