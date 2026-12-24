package com.xenostar.zapfast.feature.onboarding.welcome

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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.xenostar.zapfast.core.designsystem.component.ZapHero
import com.xenostar.zapfast.core.designsystem.generated.ZapIcons
import com.xenostar.zapfast.core.designsystem.haptics.ZapHaptic
import com.xenostar.zapfast.core.designsystem.haptics.rememberZapHaptics
import com.xenostar.zapfast.core.designsystem.icons.painter
import com.xenostar.zapfast.core.designsystem.motion.rememberZapBreathing
import com.xenostar.zapfast.core.designsystem.shape.HeroShape
import com.xenostar.zapfast.core.designsystem.shape.toShape
import com.xenostar.zapfast.core.designsystem.theme.contrastBorder
import com.xenostar.zapfast.core.designsystem.type.ZapType
import com.xenostar.zapfast.feature.onboarding.PrimaryCta
import com.xenostar.zapfast.feature.onboarding.R

/** Welcome (DESIGN §11, `Welcome-*.png`): the shape cluster, the name, the risk card and "Get started". */
@Composable
fun WelcomeScreen(checked: Boolean, onCheckedChange: (Boolean) -> Unit, onGetStarted: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(Modifier.fillMaxSize(), color = colors.background) {
        Column(Modifier.fillMaxSize().systemBarsPadding()) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                ShapeCluster()
                Text(
                    stringResource(R.string.welcome_title),
                    Modifier.padding(horizontal = 28.dp),
                    style = ZapType.displayHero
                )
                Text(
                    stringResource(R.string.welcome_tagline),
                    Modifier.padding(start = 28.dp, end = 28.dp, top = 8.dp),
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.onSurfaceVariant
                )
                RiskCard(checked, onCheckedChange, Modifier.padding(start = 20.dp, end = 20.dp, top = 24.dp))
            }
            PrimaryCta(
                stringResource(R.string.welcome_get_started),
                onGetStarted,
                Modifier.padding(horizontal = 20.dp).padding(top = 16.dp),
                enabled = checked,
                trailing = ZapIcons.ArrowForward
            )
            Text(
                stringResource(R.string.welcome_footnote),
                Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 16.dp),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun ShapeCluster() {
    val colors = MaterialTheme.colorScheme
    val breath by rememberZapBreathing()
    Box(Modifier.fillMaxWidth().height(CLUSTER_HEIGHT.dp)) {
        Box(
            Modifier
                .offset(x = 36.dp, y = 48.dp)
                .size(44.dp)
                .background(colors.tertiary, HeroShape.Sunny.toShape())
        )
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .offset(x = (-22).dp, y = 38.dp)
                .size(120.dp, 56.dp)
                .background(colors.secondaryContainer, CircleShape)
        )
        ZapHero(
            HeroShape.Cookie9,
            colors.primaryContainer,
            Modifier
                .align(Alignment.TopCenter)
                .offset(y = 54.dp)
                .size(230.dp)
                .graphicsLayer {
                    scaleX = breath
                    scaleY = breath
                }
        ) {
            Icon(ZapIcons.Bolt.painter(filled = true), null, Modifier.size(96.dp), tint = colors.onPrimaryContainer)
        }
        Box(
            Modifier
                .offset(x = 30.dp, y = 230.dp)
                .size(92.dp)
                .background(colors.tertiaryContainer, HeroShape.Clover4.toShape())
        )
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .offset(x = (-46).dp, y = 260.dp)
                .size(62.dp)
                .background(colors.primary, CircleShape)
        )
    }
}

@Composable
private fun RiskCard(checked: Boolean, onCheckedChange: (Boolean) -> Unit, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    val haptics = rememberZapHaptics()
    Surface(
        modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = colors.surfaceContainerHigh,
        border = contrastBorder()
    ) {
        Row(Modifier.padding(start = 18.dp, end = 20.dp, top = 20.dp, bottom = 12.dp)) {
            Icon(ZapIcons.Info.painter(), null, Modifier.size(24.dp), tint = colors.tertiary)
            Column(Modifier.padding(start = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(stringResource(R.string.welcome_risk_title), style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(R.string.welcome_risk_body),
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.onSurfaceVariant
                )
                Row(
                    Modifier
                        .fillMaxWidth()
                        .toggleable(checked, role = Role.Checkbox) {
                            haptics(if (it) ZapHaptic.ToggleOn else ZapHaptic.ToggleOff)
                            onCheckedChange(it)
                        }.padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(checked, onCheckedChange = null, Modifier.offset(x = (-12).dp))
                    Text(stringResource(R.string.welcome_risk_check), style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}

private const val CLUSTER_HEIGHT = 360
