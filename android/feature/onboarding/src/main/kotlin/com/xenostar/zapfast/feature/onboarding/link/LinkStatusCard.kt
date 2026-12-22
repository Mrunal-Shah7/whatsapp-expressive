package com.xenostar.zapfast.feature.onboarding.link

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.xenostar.zapfast.core.designsystem.component.ZapStatus
import com.xenostar.zapfast.core.designsystem.component.ZapStatusIndicator
import com.xenostar.zapfast.core.designsystem.generated.ZapIcons
import com.xenostar.zapfast.core.designsystem.theme.contrastBorder

/** The Link screen's status card (spec 007, AC-13): the indicator and the live status line. */
@Composable
internal fun LinkStatusCard(state: LinkUiState, modifier: Modifier = Modifier) {
    Surface(
        modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = contrastBorder()
    ) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            ZapStatusIndicator(state.status.toZapStatus())
            Text(statusText(state), Modifier.padding(start = 16.dp), style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
internal fun statusText(state: LinkUiState): String = if (state.status == LinkStatusLine.CantConnect) {
    stringResource(state.status.text, state.failure.orEmpty())
} else {
    stringResource(state.status.text)
}

@Composable
internal fun LinkStatusLine.toZapStatus(): ZapStatus = when (indicator) {
    Indicator.Loading -> ZapStatus.Loading
    Indicator.NoNetworkIcon -> ZapStatus.Icon(ZapIcons.WifiOff, MaterialTheme.colorScheme.onSurfaceVariant)
    Indicator.ErrorIcon -> ZapStatus.Icon(ZapIcons.Error, MaterialTheme.colorScheme.error)
    Indicator.Done -> ZapStatus.Done
}
