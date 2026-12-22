@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.xenostar.zapfast.core.designsystem.expressive

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.ToggleButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** The wavy progress bar (DESIGN §7, §8: Syncing): [progress] 0..1, or indeterminate while null. */
@Composable
fun ZapWavyProgress(progress: Float?, modifier: Modifier = Modifier) {
    if (progress == null) {
        LinearWavyProgressIndicator(modifier)
    } else {
        LinearWavyProgressIndicator(progress = { progress }, modifier = modifier)
    }
}

/** The round wavy progress (change 019: a download in a media bubble): [progress] 0..1, or indeterminate while null. */
@Composable
fun ZapWavyCircularProgress(progress: Float?, modifier: Modifier = Modifier) {
    if (progress == null) {
        CircularWavyProgressIndicator(modifier)
    } else {
        CircularWavyProgressIndicator(progress = { progress }, modifier = modifier)
    }
}

/**
 * A connected toggle of [count] options (DESIGN §8 "Filters": the Link tabs), 56 dp tall; the selected one is fully
 * round. [option] draws each option's content.
 */
@Composable
fun ZapConnectedToggle(
    count: Int,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    option: @Composable RowScope.(Int) -> Unit
) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)) {
        for (index in 0 until count) {
            ToggleButton(
                checked = index == selected,
                onCheckedChange = { onSelect(index) },
                modifier = Modifier.weight(1f).heightIn(min = TOGGLE_HEIGHT.dp),
                shapes =
                    when (index) {
                        0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                        count - 1 -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                        else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                    }
            ) { option(index) }
        }
    }
}

private const val TOGGLE_HEIGHT = 56
