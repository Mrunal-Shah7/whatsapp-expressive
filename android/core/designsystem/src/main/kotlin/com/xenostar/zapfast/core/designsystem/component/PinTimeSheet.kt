package com.xenostar.zapfast.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.xenostar.zapfast.core.designsystem.expressive.ZapButton
import com.xenostar.zapfast.core.designsystem.expressive.ZapButtonStyle
import com.xenostar.zapfast.core.designsystem.haptics.ZapHaptic
import com.xenostar.zapfast.core.designsystem.haptics.rememberZapHaptics

/** How long a pin lasts (change 022): one of [choices], the one at [chosen] marked, then [confirm] or [cancel]. */
@Suppress("LongParameterList")
@Composable
fun PinTimeSheet(
    title: String,
    choices: List<String>,
    chosen: Int,
    onChoose: (Int) -> Unit,
    confirm: String,
    onConfirm: () -> Unit,
    cancel: String,
    onDismiss: () -> Unit
) {
    val haptics = rememberZapHaptics()
    ZapSheet(onDismiss) {
        Text(
            title,
            Modifier.padding(start = 24.dp, end = 24.dp, bottom = 8.dp).semantics { heading() },
            style = MaterialTheme.typography.headlineSmall
        )
        Column(Modifier.selectableGroup()) {
            choices.forEachIndexed { index, choice ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .selectable(index == chosen, role = Role.RadioButton) {
                            if (index != chosen) haptics(ZapHaptic.SegmentTick)
                            onChoose(index)
                        }
                        .heightIn(min = 56.dp)
                        .padding(horizontal = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(index == chosen, onClick = null)
                    Text(choice, style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
        ) {
            ZapButton(onDismiss, style = ZapButtonStyle.Text) { Text(cancel) }
            ZapButton(onConfirm) { Text(confirm) }
        }
    }
}
