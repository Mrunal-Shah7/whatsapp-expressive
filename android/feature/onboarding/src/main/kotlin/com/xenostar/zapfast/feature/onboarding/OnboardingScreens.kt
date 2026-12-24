package com.xenostar.zapfast.feature.onboarding

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.scene.Scene
import androidx.navigation3.ui.NavDisplay
import com.xenostar.zapfast.core.designsystem.motion.rememberZapScreenTransitions
import com.xenostar.zapfast.core.designsystem.motion.zapStill

/**
 * The frame of the app's screens (change 027): one slot per screen on [stack], without Hilt, so that tests and the
 * debug app's made-up run go from screen to screen as the app does. [onBack] is Android's Back.
 *
 * One step slides in from the side and back; the main screens fade in and out (DESIGN §7). While screens move, none
 * takes a tap, so a second tap cannot reach the next screen's button.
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
    val moves = rememberZapScreenTransitions()
    val step =
        NavDisplay.transitionSpec { moves.forward() } +
            NavDisplay.popTransitionSpec { moves.back() } +
            NavDisplay.predictivePopTransitionSpec { moves.back() }
    // Link is a step, but it also takes the main screens' place when the link is lost.
    val linkStep =
        step + NavDisplay.transitionSpec { if (replacesMain()) moves.fadeThrough() else moves.forward() }
    val through =
        NavDisplay.transitionSpec { moves.fadeThrough() } +
            NavDisplay.popTransitionSpec { moves.fadeThrough() } +
            NavDisplay.predictivePopTransitionSpec { moves.fadeThrough() }

    // While two screens are half faded, the app's colour is behind them.
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        NavDisplay(
            backStack = stack,
            onBack = onBack,
            entryDecorators =
                listOf(rememberSaveableStateHolderNavEntryDecorator(), rememberViewModelStoreNavEntryDecorator()),
            entryProvider = { key ->
                when (key) {
                    WelcomeKey -> screen(key, stack, step, welcome)
                    PermissionsKey -> screen(key, stack, step, permissions)
                    LinkKey -> screen(key, stack, linkStep, link)
                    SyncKey -> screen(key, stack, step, syncing)
                    MainKey -> screen(key, stack, through, main)
                }
            }
        )
    }
}

private fun AnimatedContentTransitionScope<Scene<*>>.replacesMain() =
    initialState.entries.lastOrNull()?.contentKey == MainKey.toString()

/** A screen that takes taps once it has arrived, and that TalkBack does not find once it leaves. */
private fun screen(
    key: OnboardingKey,
    stack: List<OnboardingKey>,
    moves: Map<String, Any>,
    content: @Composable () -> Unit
) = NavEntry(key, contentKey = key.toString(), metadata = moves) {
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val arrived = lifecycle == Lifecycle.State.RESUMED
    Box(Modifier.zapStill(still = !arrived, silent = stack.lastOrNull() != key)) { content() }
}
