package com.xenostar.zapfast.shell

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.xenostar.zapfast.R
import com.xenostar.zapfast.core.designsystem.component.ZapNavBar
import com.xenostar.zapfast.core.designsystem.component.ZapNavItem
import com.xenostar.zapfast.core.designsystem.component.rememberZapNavBarState
import com.xenostar.zapfast.core.designsystem.generated.ZapIcons
import com.xenostar.zapfast.feature.chats.ChatsRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

/** The four top-level destinations (change 015). Plain keys: plan 015's departure from TRD §6.5. */
sealed interface TopLevelKey

data object ChatsKey : TopLevelKey

data object UpdatesKey : TopLevelKey

data object CallsKey : TopLevelKey

data object SettingsKey : TopLevelKey

/** The order of the nav bar's items. */
internal val topLevelKeys = listOf(ChatsKey, UpdatesKey, CallsKey, SettingsKey)

/**
 * The shell's back stack: Chats, with at most one other destination on top, so Back from any other destination
 * returns to Chats and Back from Chats leaves the shell. Scoped to the outer `MainKey` entry, so it survives rotation.
 */
@HiltViewModel
class MainShellViewModel
@Inject
constructor() : ViewModel() {
    val stack = mutableStateListOf<TopLevelKey>(ChatsKey)

    fun select(key: TopLevelKey) {
        if (stack.lastOrNull() == key) return
        stack.clear()
        stack.add(ChatsKey)
        if (key != ChatsKey) stack.add(key)
    }

    /** Pops the top destination; false when only Chats is left. */
    fun back(): Boolean {
        if (stack.size <= 1) return false
        stack.removeAt(stack.lastIndex)
        return true
    }
}

private val NavBarRoom = 80.dp + 16.dp

/**
 * The app's main shell once linked (change 015): the four destinations under the floating nav bar. [chats] draws the
 * Chats destination with the nav bar's scroll connection and the room at the bottom the bar takes.
 */
@Composable
fun MainShell(
    viewModel: MainShellViewModel = hiltViewModel(),
    chats: @Composable (NestedScrollConnection, Dp) -> Unit = { scroll, bottom ->
        ChatsRoute(scroll, bottom, onOpenChat = {})
    }
) {
    val navBar = rememberZapNavBarState()
    val bottom = NavBarRoom + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val items =
        listOf(
            ZapNavItem(ZapIcons.Chat, stringResource(R.string.nav_chats)),
            ZapNavItem(ZapIcons.DonutLarge, stringResource(R.string.nav_updates)),
            ZapNavItem(ZapIcons.Call, stringResource(R.string.nav_calls)),
            ZapNavItem(ZapIcons.Settings, stringResource(R.string.nav_settings))
        )
    Box(Modifier.fillMaxSize()) {
        NavDisplay(
            backStack = viewModel.stack,
            onBack = { viewModel.back() },
            entryDecorators =
                listOf(rememberSaveableStateHolderNavEntryDecorator(), rememberViewModelStoreNavEntryDecorator()),
            entryProvider =
                entryProvider {
                    entry<ChatsKey> { chats(navBar.connection, bottom) }
                    entry<UpdatesKey> {
                        PlaceholderDestination(
                            stringResource(R.string.nav_updates),
                            ZapIcons.DonutLarge,
                            stringResource(R.string.placeholder_updates)
                        )
                    }
                    entry<CallsKey> {
                        PlaceholderDestination(
                            stringResource(R.string.nav_calls),
                            ZapIcons.Call,
                            stringResource(R.string.placeholder_calls)
                        )
                    }
                    entry<SettingsKey> {
                        PlaceholderDestination(
                            stringResource(R.string.nav_settings),
                            ZapIcons.Settings,
                            stringResource(R.string.placeholder_settings)
                        )
                    }
                }
        )
        ZapNavBar(
            items = items,
            selectedIndex = topLevelKeys.indexOf(viewModel.stack.last()),
            onSelect = { index ->
                navBar.hidden = false
                viewModel.select(topLevelKeys[index])
            },
            modifier = Modifier.align(Alignment.BottomCenter),
            state = navBar
        )
    }
}
