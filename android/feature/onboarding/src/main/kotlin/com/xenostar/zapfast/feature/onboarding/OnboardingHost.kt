package com.xenostar.zapfast.feature.onboarding

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.xenostar.zapfast.feature.onboarding.link.LinkRoute
import com.xenostar.zapfast.feature.onboarding.permissions.PermissionsRoute
import com.xenostar.zapfast.feature.onboarding.sync.SyncingRoute
import com.xenostar.zapfast.feature.onboarding.welcome.WelcomeRoute

/**
 * The app's screens (change 007): Welcome, Permissions, Link, Syncing and, once linked, [main] (the app's main shell,
 * change 015) on one back stack. [onExit] runs when Back leaves the last screen.
 */
@Composable
fun OnboardingHost(onExit: () -> Unit, main: @Composable () -> Unit, viewModel: OnboardingViewModel = hiltViewModel()) {
    val stack = viewModel.backStack
    if (stack == null) {
        // The two flags are read in a few milliseconds; nothing to show until then.
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {}
        return
    }
    val navigate = viewModel::navigate
    OnboardingScreens(
        stack,
        onBack = { if (!viewModel.back()) onExit() },
        welcome = { WelcomeRoute(navigate) },
        permissions = { PermissionsRoute(navigate, onBack = { viewModel.backFrom(PermissionsKey) }) },
        link = { LinkRoute(navigate, onBack = { if (!viewModel.backFrom(LinkKey)) onExit() }) },
        syncing = { SyncingRoute(navigate) },
        main = main
    )
}
