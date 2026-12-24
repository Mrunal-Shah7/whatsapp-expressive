package com.xenostar.zapfast.feature.onboarding.sync

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.xenostar.zapfast.core.designsystem.component.WindowOnScreenEffect
import com.xenostar.zapfast.core.designsystem.haptics.ZapHaptic
import com.xenostar.zapfast.core.designsystem.haptics.rememberZapHaptics
import com.xenostar.zapfast.feature.onboarding.Navigate

/** Whether the user sees the screen, as [WindowOnScreenEffect] last said it: also in a pause that brings no frame. */
private class OnScreen(var yes: Boolean = false)

/** Syncing with its view model; "Open chats" goes to [navigate]. The first sync's end is felt while it is watched. */
@Composable
fun SyncingRoute(navigate: (Navigate) -> Unit, viewModel: SyncingViewModel = hiltViewModel()) {
    val currentNavigate by rememberUpdatedState(navigate)
    LaunchedEffect(viewModel) { viewModel.effects.collect { currentNavigate(it) } }
    val haptics by rememberUpdatedState(rememberZapHaptics())
    val onScreen = remember { OnScreen() }
    WindowOnScreenEffect { onScreen.yes = it }
    LaunchedEffect(viewModel) { viewModel.completed.collect { if (onScreen.yes) haptics(ZapHaptic.Confirm) } }
    val state by viewModel.state.collectAsStateWithLifecycle()
    SyncingScreen(state, viewModel::onOpenChats)
}
