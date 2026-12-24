package com.xenostar.zapfast.feature.onboarding

import androidx.compose.runtime.Composable
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay

/**
 * The frame of the app's screens (change 027): one slot per screen on [stack], without Hilt, so that tests and the
 * debug app's made-up run go from screen to screen as the app does. [onBack] is Android's Back.
 */
@Suppress("LongParameterList")
@Composable
fun OnboardingScreens(
    stack: SnapshotStateList<OnboardingKey>,
    onBack: () -> Unit,
    welcome: @Composable () -> Unit,
    permissions: @Composable () -> Unit,
    link: @Composable () -> Unit,
    syncing: @Composable () -> Unit,
    main: @Composable () -> Unit
) {
    NavDisplay(
        backStack = stack,
        onBack = onBack,
        entryDecorators =
            listOf(rememberSaveableStateHolderNavEntryDecorator(), rememberViewModelStoreNavEntryDecorator()),
        entryProvider =
            entryProvider {
                entry<WelcomeKey> { welcome() }
                entry<PermissionsKey> { permissions() }
                entry<LinkKey> { link() }
                entry<SyncKey> { syncing() }
                entry<MainKey> { main() }
            }
    )
}
