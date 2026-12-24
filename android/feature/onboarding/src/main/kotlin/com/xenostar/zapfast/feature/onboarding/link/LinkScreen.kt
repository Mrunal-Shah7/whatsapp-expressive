package com.xenostar.zapfast.feature.onboarding.link

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.snap
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.xenostar.zapfast.core.designsystem.expressive.ZapButton
import com.xenostar.zapfast.core.designsystem.expressive.ZapButtonGroup
import com.xenostar.zapfast.core.designsystem.expressive.ZapButtonSize
import com.xenostar.zapfast.core.designsystem.expressive.ZapLoadingIndicator
import com.xenostar.zapfast.core.designsystem.generated.ZapIcons
import com.xenostar.zapfast.core.designsystem.icons.painter
import com.xenostar.zapfast.core.designsystem.motion.zapEffects
import com.xenostar.zapfast.core.designsystem.motion.zapStill
import com.xenostar.zapfast.core.designsystem.shape.HeroShape
import com.xenostar.zapfast.core.designsystem.shape.toShape
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme
import com.xenostar.zapfast.core.designsystem.theme.contrastBorder
import com.xenostar.zapfast.core.designsystem.type.ZapType
import com.xenostar.zapfast.feature.onboarding.R
import com.xenostar.zapfast.feature.onboarding.StepHeader

/** Link (DESIGN §11, `LinkCode-*.png`, `LinkQR-*.png`, F-ONB-4 to F-ONB-6). */
@Composable
fun LinkScreen(
    state: LinkUiState,
    actions: LinkActions,
    snackbars: SnackbarHostState = remember { SnackbarHostState() }
) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(Modifier.fillMaxSize().systemBarsPadding()) {
            Column(Modifier.fillMaxSize()) {
                StepHeader(
                    stringResource(R.string.link_step),
                    actions.onBack,
                    Modifier.padding(top = 48.dp, end = 12.dp)
                )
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
                    TabContents(state, actions)
                }
                StatusCard(state)
            }
            SnackbarHost(snackbars, Modifier.align(Alignment.BottomCenter))
        }
    }
}

@Composable
private fun Tabs(tab: LinkTab, onTab: (LinkTab) -> Unit) {
    ZapButtonGroup(count = 2, selected = tab.ordinal, onSelect = { onTab(LinkTab.entries[it]) }) { index ->
        val (icon, label) =
            if (index == 0) ZapIcons.Pin to R.string.link_tab_code else ZapIcons.QrCode2 to R.string.link_tab_qr
        Icon(icon.painter(), null, Modifier.size(24.dp))
        Text(stringResource(label), Modifier.padding(start = 8.dp), style = MaterialTheme.typography.titleMedium)
    }
}

/**
 * The chosen tab's contents, the old ones fading out as the new ones fade in, in the same place (DESIGN §7, change
 * 027). What leaves can be neither tapped nor read. The page has the new contents' length at once. Reduced motion
 * starts it anew, so a fade that runs is over.
 */
@Composable
private fun TabContents(state: LinkUiState, actions: LinkActions) {
    val still = ZapTheme.state.reduceMotion
    val fade = zapEffects<Float>()
    key(still) {
        AnimatedContent(
            state.tab,
            Modifier.fillMaxWidth(),
            transitionSpec = {
                if (still) {
                    EnterTransition.None togetherWith ExitTransition.None using NewLengthAtOnce
                } else {
                    fadeIn(fade) togetherWith fadeOut(fade) using NewLengthAtOnce
                }
            },
            label = "tab"
        ) { tab ->
            val leaves = tab != state.tab
            Column(
                Modifier.zapStill(still = leaves, silent = leaves),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                when (tab) {
                    LinkTab.Code -> CodeTab(state, actions)
                    LinkTab.Qr -> QrTab(state, actions)
                }
            }
        }
    }
}

/** The status card belongs to the code tab and fades with it; the page takes its place only when it is gone. */
@Composable
private fun ColumnScope.StatusCard(state: LinkUiState) {
    val still = ZapTheme.state.reduceMotion
    val fade = zapEffects<Float>()
    val here = state.tab == LinkTab.Code
    key(still) {
        AnimatedVisibility(
            here,
            enter = if (still) EnterTransition.None else fadeIn(fade),
            exit = if (still) ExitTransition.None else fadeOut(fade)
        ) {
            LinkStatusCard(
                state,
                Modifier
                    .zapStill(still = !here, silent = !here)
                    .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 28.dp)
            )
        }
    }
}

/** The height of "Get code" as it was last drawn: the code card opens from there. Only this tab reads and writes it. */
private class ButtonHeight(var px: Int? = null)

@Composable
private fun CodeTab(state: LinkUiState, actions: LinkActions) {
    val button = remember { ButtonHeight() }
    // One height for both: at a large font the number's label takes two lines.
    Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
        // "Code expired" is there at once, as is a code whose button was not on screen.
        OpeningFrom(if (state.code != null) button.px else null) { CodeCard(state, actions) }
    } else {
        GetCodeButton(state, actions.onGetCode, Modifier.onSizeChanged { button.px = it.height })
    }
    Steps()
}

@Composable
private fun CountryField(state: LinkUiState, onCountry: (Country) -> Unit) {
    var open by remember { mutableStateOf(false) }
    // The list is a window of its own: it would stay open over the next screen.
    val linked = state.status == LinkStatusLine.Linked
    LaunchedEffect(linked) { if (linked) open = false }
    Box {
        Surface(
            Modifier.widthIn(min = 96.dp).heightIn(min = 56.dp).fillMaxHeight().clickable { open = true },
            shape = RoundedCornerShape(FIELD_RADIUS),
            color = MaterialTheme.colorScheme.surfaceContainerHighest
        ) {
            Column(Modifier.padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp)) {
                Text(
                    stringResource(R.string.link_country),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    softWrap = false
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("+${state.countryCode}", style = MaterialTheme.typography.bodyLarge)
                    Icon(ZapIcons.ArrowDropDown.painter(), null, Modifier.size(24.dp))
                }
            }
        }
        DropdownMenu(open, onDismissRequest = { open = false }, border = contrastBorder()) {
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
private fun GetCodeButton(state: LinkUiState, onGetCode: () -> Unit, modifier: Modifier) {
    ZapButton(
        onGetCode,
        modifier.fillMaxWidth(),
        ZapButtonSize.Medium,
        enabled = state.canGetCode && !state.pending
    ) {
        if (state.pending) {
            ZapLoadingIndicator(Modifier.size(32.dp))
        } else {
            Text(stringResource(R.string.link_get_code), style = MaterialTheme.typography.titleMedium)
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
                    Modifier.size(
                        32.dp
                    ).background(MaterialTheme.colorScheme.secondaryContainer, HeroShape.Cookie6.toShape()),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "${index + 1}",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
                Text(stringResource(step), Modifier.padding(start = 20.dp), style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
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

/** Without a size of its own the page would keep the old contents' length, if longer, until they are gone. */
private val NewLengthAtOnce = SizeTransform(clip = false) { _, _ -> snap() }
