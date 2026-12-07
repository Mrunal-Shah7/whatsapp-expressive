package com.xenostar.zapfast.feature.onboarding.welcome

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.xenostar.zapfast.feature.onboarding.Navigate

/** Welcome with its view model; moves go to [navigate]. */
@Composable
fun WelcomeRoute(navigate: (Navigate) -> Unit, viewModel: WelcomeViewModel = hiltViewModel()) {
    val currentNavigate by rememberUpdatedState(navigate)
    LaunchedEffect(viewModel) { viewModel.effects.collect { currentNavigate(it) } }
    WelcomeScreen(viewModel.checked, viewModel::onCheckedChange, viewModel::onGetStarted)
}
