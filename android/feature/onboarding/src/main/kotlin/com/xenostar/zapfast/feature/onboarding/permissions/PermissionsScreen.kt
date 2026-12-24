package com.xenostar.zapfast.feature.onboarding.permissions

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.xenostar.zapfast.core.designsystem.component.ZapGrantBadge
import com.xenostar.zapfast.core.designsystem.expressive.ZapButton
import com.xenostar.zapfast.core.designsystem.expressive.ZapButtonStyle
import com.xenostar.zapfast.core.designsystem.generated.ZapIcon
import com.xenostar.zapfast.core.designsystem.generated.ZapIcons
import com.xenostar.zapfast.core.designsystem.icons.painter
import com.xenostar.zapfast.core.designsystem.shape.HeroShape
import com.xenostar.zapfast.core.designsystem.theme.contrastBorder
import com.xenostar.zapfast.core.designsystem.type.ZapType
import com.xenostar.zapfast.feature.onboarding.PrimaryCta
import com.xenostar.zapfast.feature.onboarding.R
import com.xenostar.zapfast.feature.onboarding.StepHeader

/** Permissions (DESIGN §11, `Permissions-*.png`, F-ONB-2, F-ONB-3). Continue is always enabled. */
@Composable
fun PermissionsScreen(
    notifications: CardState,
    battery: CardState,
    onBack: () -> Unit,
    onAllowNotifications: () -> Unit,
    onAllowBattery: () -> Unit,
    onNotNow: () -> Unit,
    onContinue: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Surface(Modifier.fillMaxSize(), color = colors.background) {
        Column(Modifier.fillMaxSize().systemBarsPadding()) {
            StepHeader(stringResource(R.string.permissions_step), onBack, Modifier.padding(top = 48.dp, end = 12.dp))
            Column(
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    stringResource(R.string.permissions_title),
                    Modifier.padding(start = 8.dp, top = 20.dp),
                    style = ZapType.onboardingTitle
                )
                Text(
                    stringResource(R.string.permissions_body),
                    Modifier.padding(start = 8.dp, end = 8.dp, bottom = 8.dp),
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.onSurfaceVariant
                )
                NotificationsCard(notifications, onAllowNotifications)
                BatteryCard(battery, onAllowBattery, onNotNow)
                LaterCard()
            }
            PrimaryCta(
                stringResource(R.string.permissions_continue),
                onContinue,
                Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 28.dp)
            )
        }
    }
}

@Composable
private fun NotificationsCard(state: CardState, onAllow: () -> Unit) {
    val allowed = state == CardState.Allowed
    PermissionCard(
        granted = allowed,
        shape = HeroShape.Cookie6,
        icon = ZapIcons.Notifications,
        title = stringResource(R.string.permissions_notifications),
        subtitle =
            stringResource(if (allowed) R.string.permissions_allowed else R.string.permissions_notifications_why)
    ) {
        if (!allowed) {
            Actions(
                allowLabel =
                    stringResource(
                        if (state ==
                            CardState.OpenSettings
                        ) {
                            R.string.permissions_open_settings
                        } else {
                            R.string.permissions_allow
                        }
                    ),
                onAllow = onAllow
            )
        }
    }
}

@Composable
private fun BatteryCard(state: CardState, onAllow: () -> Unit, onNotNow: () -> Unit) {
    val subtitle =
        when (state) {
            CardState.Allowed -> R.string.permissions_allowed
            CardState.Declined -> R.string.permissions_battery_declined
            else -> R.string.permissions_battery_why
        }
    PermissionCard(
        granted = state == CardState.Allowed,
        shape = HeroShape.Clover4,
        icon = ZapIcons.BatteryChargingFull,
        title = stringResource(R.string.permissions_battery),
        subtitle = stringResource(subtitle)
    ) {
        if (state == CardState.Ask) {
            Text(
                stringResource(R.string.permissions_battery_rationale),
                Modifier.padding(top = 12.dp),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (state != CardState.Allowed) {
            Actions(
                allowLabel = stringResource(R.string.permissions_allow),
                onAllow = onAllow,
                onNotNow = if (state == CardState.Ask) onNotNow else null
            )
        }
    }
}

@Composable
private fun PermissionCard(
    granted: Boolean,
    shape: HeroShape,
    icon: ZapIcon,
    title: String,
    subtitle: String,
    extra: @Composable () -> Unit
) {
    Surface(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(CARD_RADIUS.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = contrastBorder()
    ) {
        Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ZapGrantBadge(granted, shape, icon)
                Column(Modifier.padding(start = 16.dp)) {
                    Text(title, style = MaterialTheme.typography.titleMedium)
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            extra()
        }
    }
}

@Composable
private fun Actions(allowLabel: String, onAllow: () -> Unit, onNotNow: (() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().padding(top = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onNotNow != null) {
            ZapButton(onNotNow, style = ZapButtonStyle.Text) { Text(stringResource(R.string.permissions_not_now)) }
        }
        ZapButton(onAllow) { Text(allowLabel) }
    }
}

@Composable
private fun LaterCard() {
    val colors = MaterialTheme.colorScheme
    Surface(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(CARD_RADIUS.dp),
        color = colors.background,
        border = BorderStroke(1.dp, colors.outlineVariant)
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(48.dp).background(colors.surfaceContainerHighest, RoundedCornerShape(16.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(ZapIcons.Mic.painter(), null, Modifier.size(24.dp), tint = colors.onSurfaceVariant)
            }
            Column(Modifier.padding(start = 16.dp)) {
                Text(stringResource(R.string.permissions_later), style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(R.string.permissions_later_why),
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.onSurfaceVariant
                )
            }
        }
    }
}

private const val CARD_RADIUS = 28
