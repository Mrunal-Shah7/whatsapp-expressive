package com.xenostar.zapfast.feature.conversation

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.xenostar.zapfast.core.designsystem.component.Choice
import com.xenostar.zapfast.core.designsystem.component.ChoiceDialog
import com.xenostar.zapfast.core.designsystem.component.ReactionRow
import com.xenostar.zapfast.core.designsystem.component.ReactionsSheet
import com.xenostar.zapfast.core.designsystem.component.SelectTextSheet
import com.xenostar.zapfast.core.designsystem.component.markupText

/** What is open over the conversation (spec 022): who reacted, a message's text, or the question before a delete. */
@Composable
internal fun ConversationPanel(panel: PanelUi, callbacks: SelectionCallbacks) {
    when (panel) {
        is PanelUi.Reactions -> {
            val hint = stringResource(R.string.conv_reaction_remove_hint)
            ReactionsSheet(
                stringResource(R.string.conv_reactions),
                stringResource(R.string.conv_reactions_all),
                panel.rows.map {
                    if (it.own) {
                        ReactionRow(it.id, it.name, it.emoji, hint, callbacks.onRemoveReaction)
                    } else {
                        ReactionRow(it.id, it.name, it.emoji)
                    }
                },
                callbacks.onClosePanel
            )
        }

        is PanelUi.SelectText -> {
            val accent = MaterialTheme.colorScheme.primary
            val quoteBar = MaterialTheme.colorScheme.onSurfaceVariant
            val text = remember(panel.spans, accent, quoteBar) {
                markupText(panel.spans, accent, quoteBar, tappable = false)
            }
            // Its closing ends the selection too (spec 022, "Select text").
            SelectTextSheet(stringResource(R.string.conv_select_text), text, callbacks.onClose)
        }

        is PanelUi.Delete -> ChoiceDialog(
            pluralStringResource(R.plurals.conv_delete_question, panel.count, panel.count),
            buildList {
                if (panel.everyone) {
                    add(Choice(stringResource(R.string.conv_delete_everyone), callbacks.onDeleteForEveryone))
                }
                add(Choice(stringResource(R.string.conv_delete_me), callbacks.onDeleteForMe))
                add(Choice(stringResource(R.string.conv_delete_cancel), callbacks.onClosePanel))
            },
            callbacks.onClosePanel
        )
    }
}
