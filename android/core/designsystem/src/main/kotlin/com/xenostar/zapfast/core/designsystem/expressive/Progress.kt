@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.xenostar.zapfast.core.designsystem.expressive

import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.WavyProgressIndicatorDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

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
fun ZapWavyCircularProgress(progress: Float?, modifier: Modifier = Modifier, color: Color? = null) {
    val line = color ?: WavyProgressIndicatorDefaults.indicatorColor
    val track = color?.copy(alpha = TRACK_ALPHA) ?: WavyProgressIndicatorDefaults.trackColor
    if (progress == null) {
        CircularWavyProgressIndicator(modifier, line, track)
    } else {
        CircularWavyProgressIndicator(progress = { progress }, modifier = modifier, color = line, trackColor = track)
    }
}

private const val TRACK_ALPHA = 0.3f
