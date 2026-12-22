package com.xenostar.zapfast.feature.onboarding.link

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.xenostar.zapfast.core.designsystem.haptics.ZapHaptic
import com.xenostar.zapfast.core.designsystem.haptics.rememberZapHaptics
import com.xenostar.zapfast.feature.onboarding.Navigate
import com.xenostar.zapfast.feature.onboarding.R
import kotlinx.coroutines.launch

/** Link with its view model: brightness while the QR shows, the copy, the haptic when linked. */
@Composable
fun LinkRoute(navigate: (Navigate) -> Unit, onBack: () -> Unit, viewModel: LinkViewModel = hiltViewModel()) {
    val currentNavigate by rememberUpdatedState(navigate)
    LaunchedEffect(viewModel) { viewModel.effects.collect { currentNavigate(it) } }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val haptics = rememberZapHaptics()
    val snackbars = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val copied = stringResource(R.string.link_code_copied)

    QrBrightness(active = state.tab == LinkTab.Qr)
    val currentHaptics by rememberUpdatedState(haptics)
    LaunchedEffect(viewModel) { viewModel.linkedOnce.collect { currentHaptics(ZapHaptic.Confirm) } }

    LinkScreen(
        state,
        LinkActions(
            onBack = onBack,
            onTab = viewModel::onTab,
            onCountry = viewModel::onCountry,
            onOtherCode = viewModel::onOtherCode,
            onNumber = viewModel::onNumber,
            onGetCode = viewModel::onGetCode,
            onCopy = { code ->
                haptics(ZapHaptic.Confirm)
                if (copyCode(context, code)) scope.launch { snackbars.showSnackbar(copied) }
            }
        ),
        snackbars
    )
}
