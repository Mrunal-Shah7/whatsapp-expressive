package com.xenostar.zapfast.feature.onboarding.sync

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.xenostar.zapfast.feature.onboarding.Navigate

/** Syncing with its view model; "Open chats" goes to [navigate]. */
@Composable
fun SyncingRoute(navigate: (Navigate) -> Unit, viewModel: SyncingViewModel = hiltViewModel()) {
    val currentNavigate by rememberUpdatedState(navigate)
    LaunchedEffect(viewModel) { viewModel.effects.collect { currentNavigate(it) } }
    val state by viewModel.state.collectAsStateWithLifecycle()
    SyncingScreen(state, viewModel::onOpenChats)
}
