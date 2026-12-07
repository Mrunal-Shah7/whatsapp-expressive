package com.xenostar.zapfast.feature.onboarding.link

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.xenostar.zapfast.core.designsystem.component.ZapStatus
import com.xenostar.zapfast.core.designsystem.component.ZapStatusIndicator
import com.xenostar.zapfast.core.designsystem.expressive.ZapConnectedToggle
import com.xenostar.zapfast.core.designsystem.expressive.ZapLoadingIndicator
import com.xenostar.zapfast.core.designsystem.generated.ZapIcons
import com.xenostar.zapfast.core.designsystem.icons.painter
import com.xenostar.zapfast.core.designsystem.shape.HeroShape
import com.xenostar.zapfast.core.designsystem.shape.toShape
import com.xenostar.zapfast.core.designsystem.type.ZapType
import com.xenostar.zapfast.core.designsystem.type.tabular
import com.xenostar.zapfast.feature.onboarding.PrimaryCta
import com.xenostar.zapfast.feature.onboarding.R
import com.xenostar.zapfast.feature.onboarding.StepHeader
import com.xenostar.zapfast.feature.onboarding.countdown

/** The Link screen's actions. */
class LinkActions(
    val onBack: () -> Unit = {},
    val onTab: (LinkTab) -> Unit = {},
    val onCountry: (Country) -> Unit = {},
    val onOtherCode: (String) -> Unit = {},
    val onNumber: (String) -> Unit = {},
    val onGetCode: () -> Unit = {},
    val onCopy: (String) -> Unit = {}
)

/** Link (DESIGN §11, `LinkCode-*.png`, `LinkQR-*.png`, F-ONB-4 to F-ONB-6). */
@Composable
fun LinkScreen(state: LinkUiState, actions: LinkActions, snackbars: SnackbarHostState = remember { SnackbarHostState() }) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(Modifier.fillMaxSize().systemBarsPadding()) {
            Column(Modifier.fillMaxSize()) {
                StepHeader(stringResource(R.string.link_step), actions.onBack, Modifier.padding(top = 48.dp, end = 12.dp))
                Column(
                    Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        stringResource(R.string.link_title),
                        Modifier.padding(start = 4.dp, top = 20.dp),
                        style = ZapType.onboardingTitle
                    )
                    Tabs(state.tab, actions.onTab)
                    when (state.tab) {
                        LinkTab.Code -> CodeTab(state, actions)
                        LinkTab.Qr -> QrTab(state, actions)
                    }
                }
                if (state.tab == LinkTab.Code) {
                    StatusCard(state, Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 28.dp))
                }
            }
            SnackbarHost(snackbars, Modifier.align(Alignment.BottomCenter))
        }
    }
}

@Composable
private fun Tabs(tab: LinkTab, onTab: (LinkTab) -> Unit) {
    ZapConnectedToggle(count = 2, selected = tab.ordinal, onSelect = { onTab(LinkTab.entries[it]) }) { index ->
        val (icon, label) =
            if (index == 0) ZapIcons.Pin to R.string.link_tab_code else ZapIcons.QrCode2 to R.string.link_tab_qr
        Icon(icon.painter(), null, Modifier.size(24.dp))
        Text(stringResource(label), Modifier.padding(start = 8.dp), style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun CodeTab(state: LinkUiState, actions: LinkActions) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        CountryField(state, actions.onCountry)
        TextField(
            value = state.number,
            onValueChange = actions.onNumber,
            modifier = Modifier.weight(1f),
            label = { Text(stringResource(R.string.link_number)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            shape = RoundedCornerShape(FIELD_RADIUS),
            colors = fieldColors()
        )
    }
    if (state.country == OTHER_COUNTRY) {
        TextField(
            value = state.otherCode,
            onValueChange = actions.onOtherCode,
            modifier = Modifier.width(160.dp),
            label = { Text(stringResource(R.string.link_country_code)) },
            prefix = { Text("+") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            shape = RoundedCornerShape(FIELD_RADIUS),
            colors = fieldColors()
        )
    }
    state.error?.let {
        Text(
            stringResource(R.string.link_request_failed, it),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error
        )
    }
    if (state.code != null || state.codeExpired) {
        CodeCard(state, actions)
    } else {
        GetCodeButton(state, actions.onGetCode)
    }
    Steps()
}

@Composable
private fun CountryField(state: LinkUiState, onCountry: (Country) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        Surface(
            Modifier.width(96.dp).heightIn(min = 56.dp).clickable { open = true },
            shape = RoundedCornerShape(FIELD_RADIUS),
            color = MaterialTheme.colorScheme.surfaceContainerHighest
        ) {
            Column(Modifier.padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp)) {
                Text(
                    stringResource(R.string.link_country),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("+${state.countryCode}", style = MaterialTheme.typography.bodyLarge)
                    Icon(ZapIcons.ArrowDropDown.painter(), null, Modifier.size(24.dp))
                }
            }
        }
        DropdownMenu(open, onDismissRequest = { open = false }) {
            for (country in COUNTRIES) {
                val name = stringResource(country.name)
                DropdownMenuItem(
                    text = { Text(if (country == OTHER_COUNTRY) name else "+${country.code} $name") },
                    onClick = {
                        open = false
                        onCountry(country)
                    }
                )
            }
        }
    }
}

@Composable
private fun GetCodeButton(state: LinkUiState, onGetCode: () -> Unit) {
    Button(onGetCode, Modifier.fillMaxWidth().heightIn(min = 56.dp), enabled = state.canGetCode && !state.pending) {
        if (state.pending) {
            ZapLoadingIndicator(Modifier.size(32.dp))
        } else {
            Text(stringResource(R.string.link_get_code), style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun CodeCard(state: LinkUiState, actions: LinkActions) {
    val colors = MaterialTheme.colorScheme
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(28.dp), color = colors.primaryContainer) {
        Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 18.dp)) {
            Text(
                stringResource(R.string.link_code_heading),
                style = MaterialTheme.typography.labelLarge,
                color = colors.onPrimaryContainer
            )
            val code = state.code
            if (code == null) {
                Text(
                    stringResource(R.string.link_code_expired),
                    Modifier.padding(top = 8.dp),
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.onPrimaryContainer
                )
                Button(actions.onGetCode, Modifier.padding(top = 12.dp), enabled = state.canGetCode) {
                    Text(stringResource(R.string.link_get_new_code))
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        code.text.chunked(CODE_HALF).joinToString("-"),
                        Modifier.weight(1f),
                        style = ZapType.pairingCode,
                        color = colors.onPrimaryContainer,
                        maxLines = 1
                    )
                    IconButton(
                        { actions.onCopy(code.text) },
                        Modifier.size(48.dp).background(Color.White.copy(alpha = COPY_SCRIM), CircleShape)
                    ) {
                        Icon(ZapIcons.ContentCopy.painter(), stringResource(R.string.link_copy_code), tint = colors.onPrimaryContainer)
                    }
                }
                Text(
                    stringResource(R.string.link_new_code_in, countdown(code.secondsLeft)),
                    Modifier.padding(top = 6.dp),
                    style = MaterialTheme.typography.bodyMedium.tabular(),
                    color = colors.onPrimaryContainer
                )
            }
        }
    }
}

@Composable
private fun Steps() {
    val steps =
        listOf(R.string.link_step_open, R.string.link_step_devices, R.string.link_step_instead, R.string.link_step_type)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        steps.forEachIndexed { index, step ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(32.dp).background(MaterialTheme.colorScheme.secondaryContainer, HeroShape.Cookie6.toShape()),
                    contentAlignment = Alignment.Center
                ) {
                    Text("${index + 1}", style = MaterialTheme.typography.titleSmall)
                }
                Text(stringResource(step), Modifier.padding(start = 20.dp), style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

@Composable
private fun QrTab(state: LinkUiState, actions: LinkActions) {
    val qr = state.qr
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        if (state.qrShown && qr != null) {
            QrTile(qr.payload)
        } else {
            Surface(Modifier.size(300.dp), shape = RoundedCornerShape(36.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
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
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        AssistChip(
            onClick = {},
            label = { Text(stringResource(R.string.link_brightness)) },
            leadingIcon = { Icon(ZapIcons.BrightnessHigh.painter(), null, Modifier.size(18.dp)) }
        )
        val left = qr?.secondsLeft
        if (state.qrShown && left != null) {
            AssistChip(
                onClick = {},
                label = { Text(stringResource(R.string.link_refreshes_in, countdown(left))) },
                leadingIcon = { Icon(ZapIcons.Autorenew.painter(), null, Modifier.size(18.dp)) }
            )
        }
    }
    Text(
        stringResource(R.string.link_qr_how),
        Modifier.fillMaxWidth(),
        style = MaterialTheme.typography.bodyLarge,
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

@Composable
private fun StatusCard(state: LinkUiState, modifier: Modifier = Modifier) {
    Surface(modifier.fillMaxWidth(), shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            ZapStatusIndicator(state.status.toZapStatus())
            Text(statusText(state), Modifier.padding(start = 16.dp), style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun statusText(state: LinkUiState): String =
    if (state.status == LinkStatusLine.CantConnect) {
        stringResource(state.status.text, state.failure.orEmpty())
    } else {
        stringResource(state.status.text)
    }

@Composable
private fun LinkStatusLine.toZapStatus(): ZapStatus = when (indicator) {
    Indicator.Loading -> ZapStatus.Loading
    Indicator.NoNetworkIcon -> ZapStatus.Icon(ZapIcons.WifiOff, MaterialTheme.colorScheme.onSurfaceVariant)
    Indicator.ErrorIcon -> ZapStatus.Icon(ZapIcons.Error, MaterialTheme.colorScheme.error)
    Indicator.Done -> ZapStatus.Done
}

@Composable
private fun fieldColors() = TextFieldDefaults.colors(
    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
    focusedIndicatorColor = Color.Transparent,
    unfocusedIndicatorColor = Color.Transparent,
    unfocusedLabelColor = MaterialTheme.colorScheme.primary
)

private val FIELD_RADIUS = 16.dp
private const val CODE_HALF = 4
private const val COPY_SCRIM = 0.14f
