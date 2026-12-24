package com.xenostar.zapfast.feature.onboarding.sync

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.xenostar.zapfast.core.designsystem.component.ZapHero
import com.xenostar.zapfast.core.designsystem.expressive.ZapWavyProgress
import com.xenostar.zapfast.core.designsystem.generated.ZapIcons
import com.xenostar.zapfast.core.designsystem.icons.painter
import com.xenostar.zapfast.core.designsystem.motion.rememberZapRotation
import com.xenostar.zapfast.core.designsystem.shape.HeroShape
import com.xenostar.zapfast.core.designsystem.shape.toShape
import com.xenostar.zapfast.core.designsystem.theme.contrastBorder
import com.xenostar.zapfast.core.designsystem.type.ZapType
import com.xenostar.zapfast.core.designsystem.type.tabular
import com.xenostar.zapfast.feature.onboarding.PrimaryCta
import com.xenostar.zapfast.feature.onboarding.R

/** Syncing (DESIGN §11, `Syncing-*.png`, F-ONB-7). "Open chats" is enabled at once. */
@Composable
fun SyncingScreen(state: SyncUiState, onOpenChats: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(Modifier.fillMaxSize(), color = colors.background) {
        Column(Modifier.fillMaxSize().systemBarsPadding()) {
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                LinkedHero()
                Text(
                    stringResource(R.string.sync_title),
                    Modifier.padding(horizontal = 24.dp),
                    style = ZapType.onboardingTitle,
                    textAlign = TextAlign.Center
                )
                Text(
                    state.number?.let { stringResource(R.string.sync_shown_as_with_number, it) }
                        ?: stringResource(R.string.sync_shown_as),
                    Modifier.padding(start = 32.dp, end = 32.dp, top = 12.dp),
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                SyncCard(state.percent, state.finished, Modifier.padding(start = 20.dp, end = 20.dp, top = 28.dp))
            }
            PrimaryCta(
                stringResource(R.string.sync_open_chats),
                onOpenChats,
                Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 28.dp)
            )
        }
    }
}

@Composable
private fun LinkedHero() {
    val colors = MaterialTheme.colorScheme
    val turn by rememberZapRotation(ROTATION_MILLIS)
    Box(Modifier.fillMaxWidth().height(HERO_AREA.dp)) {
        Box(
            Modifier
                .align(Alignment.TopCenter)
                .offset(y = 76.dp)
                .size(240.dp)
                .graphicsLayer { rotationZ = turn }
                .background(colors.primaryContainer, HeroShape.SoftBurst.toShape())
        )
        ZapHero(
            HeroShape.Cookie9,
            colors.primary,
            Modifier
                .align(Alignment.TopCenter)
                .offset(y = 116.dp)
                .size(160.dp)
        ) {
            Icon(ZapIcons.Check.painter(), null, Modifier.size(72.dp), tint = colors.onPrimary)
        }
        Box(
            Modifier
                .offset(x = 40.dp, y = 334.dp)
                .size(90.dp, 40.dp)
                .background(colors.secondaryContainer, CircleShape)
        )
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .offset(x = (-44).dp, y = 318.dp)
                .size(52.dp)
                .background(colors.tertiaryContainer, HeroShape.Clover4.toShape())
        )
    }
}

/** The sync card, on Syncing while the history syncs. */
@Composable
internal fun SyncCard(percent: Int?, finished: Boolean, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = colors.surfaceContainerHigh,
        border = contrastBorder()
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(if (finished) R.string.sync_done else R.string.sync_running),
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium
                )
                if (percent != null) {
                    Text(
                        stringResource(R.string.sync_percent, percent),
                        style = MaterialTheme.typography.titleMedium.tabular(),
                        color = colors.primary
                    )
                }
            }
            ZapWavyProgress(percent?.let { it / FULL.toFloat() }, Modifier.fillMaxWidth())
            Text(
                stringResource(R.string.sync_older),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant
            )
        }
    }
}

private const val FULL = 100
private const val ROTATION_MILLIS = 30_000
private const val HERO_AREA = 400
