package com.xenostar.zapfast.feature.onboarding.link

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.xenostar.zapfast.core.designsystem.component.ZapStatusIndicator
import com.xenostar.zapfast.core.designsystem.generated.ZapIcon
import com.xenostar.zapfast.core.designsystem.generated.ZapIcons
import com.xenostar.zapfast.core.designsystem.icons.painter
import com.xenostar.zapfast.core.designsystem.theme.contrastBorder
import com.xenostar.zapfast.core.designsystem.type.tabular
import com.xenostar.zapfast.feature.onboarding.PrimaryCta
import com.xenostar.zapfast.feature.onboarding.R
import com.xenostar.zapfast.feature.onboarding.countdown

/** The QR code, what helps to scan it, and the way to the pairing code (DESIGN §11 "LinkQR"). */
@Composable
internal fun QrTab(state: LinkUiState, actions: LinkActions) {
    val qr = state.qr
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        if (state.qrShown && qr != null) {
            QrTile(qr.payload)
        } else {
            Surface(
                Modifier.size(300.dp),
                shape = RoundedCornerShape(36.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = contrastBorder()
            ) {
                Column(
                    Modifier.padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    ZapStatusIndicator(state.status.toZapStatus(), size = 48.dp)
                    Text(statusText(state), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
                }
            }
        }
    }
    // Under each other where they do not fit side by side; digits of equal width, so they never change places.
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        InfoChip(ZapIcons.BrightnessHigh, stringResource(R.string.link_brightness))
        val left = qr?.secondsLeft
        if (state.qrShown && left != null) {
            val turn = refreshTurn(qr.payload)
            InfoChip(
                ZapIcons.Autorenew,
                stringResource(R.string.link_refreshes_in, countdown(left)),
                angle = { turn.value }
            )
        }
    }
    Text(
        stringResource(R.string.link_qr_how),
        Modifier.fillMaxWidth(),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center
    )
    Text(
        stringResource(R.string.link_same_phone),
        Modifier.fillMaxWidth().padding(top = 16.dp),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center
    )
    PrimaryCta(
        stringResource(R.string.link_use_code),
        { actions.onTab(LinkTab.Code) },
        Modifier.padding(bottom = 28.dp),
        tonal = true
    )
}

/** A status pill beside the QR (`LinkQR-*.png`): information only, so not clickable. */
@Composable
private fun InfoChip(icon: ZapIcon, text: String, angle: (() -> Float)? = null) {
    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Row(
            Modifier.heightIn(min = 32.dp).padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val turned = if (angle != null) Modifier.graphicsLayer { rotationZ = angle() } else Modifier
            Icon(icon.painter(), null, turned.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(text, style = MaterialTheme.typography.labelLarge.tabular())
        }
    }
}
