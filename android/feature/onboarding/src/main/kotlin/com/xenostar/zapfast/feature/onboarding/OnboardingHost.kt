package com.xenostar.zapfast.feature.onboarding

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.xenostar.zapfast.feature.onboarding.home.HomeRoute
import com.xenostar.zapfast.feature.onboarding.link.LinkRoute
import com.xenostar.zapfast.feature.onboarding.permissions.PermissionsRoute
import com.xenostar.zapfast.feature.onboarding.sync.SyncingRoute
import com.xenostar.zapfast.feature.onboarding.welcome.WelcomeRoute

/**
 * The app's screens until the chat list (change 007): Welcome, Permissions, Link, Syncing and Home on one back stack.
 * [onExit] runs when Back leaves the last screen.
 */
@Composable
fun OnboardingHost(onExit: () -> Unit, viewModel: OnboardingViewModel = hiltViewModel()) {
    val stack = viewModel.backStack
    if (stack == null) {
        // The two flags are read in a few milliseconds; nothing to show until then.
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {}
        return
    }
    val navigate = viewModel::navigate
    NavDisplay(
        backStack = stack,
        onBack = { if (!viewModel.back()) onExit() },
        entryDecorators =
            listOf(rememberSaveableStateHolderNavEntryDecorator(), rememberViewModelStoreNavEntryDecorator()),
        entryProvider =
            entryProvider {
                entry<WelcomeKey> { WelcomeRoute(navigate) }
                entry<PermissionsKey> { PermissionsRoute(navigate, onBack = { viewModel.back() }) }
                entry<LinkKey> { LinkRoute(navigate, onBack = { if (!viewModel.back()) onExit() }) }
                entry<SyncKey> { SyncingRoute(navigate) }
                entry<HomeKey> { HomeRoute() }
            }
    )
}
