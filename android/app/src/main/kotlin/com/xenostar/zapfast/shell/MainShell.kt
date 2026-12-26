@file:OptIn(ExperimentalSharedTransitionApi::class)

package com.xenostar.zapfast.shell

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.LocalNavAnimatedContentScope
import androidx.navigation3.ui.NavDisplay
import com.xenostar.zapfast.R
import com.xenostar.zapfast.core.data.PictureInPicture
import com.xenostar.zapfast.core.designsystem.component.LocalZapSharedTransition
import com.xenostar.zapfast.core.designsystem.component.ZapNavBar
import com.xenostar.zapfast.core.designsystem.component.ZapNavBarState
import com.xenostar.zapfast.core.designsystem.component.ZapNavItem
import com.xenostar.zapfast.core.designsystem.component.ZapSharedTransition
import com.xenostar.zapfast.core.designsystem.component.rememberZapNavBarState
import com.xenostar.zapfast.core.designsystem.generated.ZapIcons
import com.xenostar.zapfast.core.designsystem.motion.ZapSpeed
import com.xenostar.zapfast.core.designsystem.motion.rememberZapScreenTransitions
import com.xenostar.zapfast.core.designsystem.motion.zapEffects
import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.ForwardRequest
import com.xenostar.zapfast.core.model.MessageRef
import com.xenostar.zapfast.core.model.ViewerRequest
import com.xenostar.zapfast.feature.chats.ChatsRoute
import com.xenostar.zapfast.feature.conversation.ConversationRoute
import com.xenostar.zapfast.feature.conversation.forward.ForwardRoute
import com.xenostar.zapfast.feature.conversation.info.MessageInfoRoute
import com.xenostar.zapfast.feature.conversation.send.SendRoute
import com.xenostar.zapfast.feature.mediaviewer.MediaViewerRoute
import com.xenostar.zapfast.feature.mediaviewer.ViewerHooks
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** An entry of the shell's back stack: a top-level destination or a conversation (change 016). */
sealed interface ShellKey

/** The four top-level destinations (change 015). Plain keys: plan 015's departure from TRD §6.5. */
sealed interface TopLevelKey : ShellKey

/** An open conversation (change 016). */
data class ConversationKey(val chatId: String) : ShellKey

/** A photo, video or GIF full screen, over its conversation (change 019). */
data class MediaViewerKey(val request: ViewerRequest) : ShellKey

/**
 * Choosing where messages go, over their conversation or its viewer (change 022). [opening] tells it from the last,
 * which keeps its state until it has left the screen: as text the two are the same, since they name nobody.
 */
data class ForwardKey(val request: ForwardRequest, val opening: Int) : ShellKey

/** Who got a message, over its conversation (change 022); [opening] as in [ForwardKey]. */
data class MessageInfoKey(val ref: MessageRef, val opening: Int) : ShellKey

/** What a chat is about to be sent, over its conversation (change 028); [opening] as in [ForwardKey]. */
data class SendKey(val chat: ChatId, val opening: Int) : ShellKey

data object ChatsKey : TopLevelKey

data object UpdatesKey : TopLevelKey

data object CallsKey : TopLevelKey

data object SettingsKey : TopLevelKey

/** The order of the nav bar's items. */
internal val topLevelKeys = listOf(ChatsKey, UpdatesKey, CallsKey, SettingsKey)

/**
 * The shell's back stack: Chats, then at most one other destination, a conversation, and over it its viewer, the
 * forward screen (over the viewer too), message info or the send preview, so
 * Back returns to Chats and Back from Chats leaves the shell. Scoped to the outer `MainKey` entry, so it survives
 * rotation.
 */
@HiltViewModel
class MainShellViewModel
@Inject
constructor() : ViewModel() {
    val stack = mutableStateListOf<ShellKey>(ChatsKey)
    private var openings = 0

    /** The top entry, for the conversation's visibility rule (spec 016, "Read receipts"). */
    val top: ShellKey get() = stack.last()

    /** Opens a conversation over the current destination, replacing a conversation already on top. */
    fun open(chat: ChatId) {
        val key = ConversationKey(chat.value)
        // Nothing of one conversation stays under another.
        while (stack.lastOrNull() !is ConversationKey && stack.lastOrNull() !is TopLevelKey) {
            stack.removeAt(stack.lastIndex)
        }
        if (stack.lastOrNull() == key) return
        if (stack.lastOrNull() is ConversationKey) stack.removeAt(stack.lastIndex)
        stack.add(key)
    }

    /** Closes what lies over the conversation, for a question it has. */
    fun showConversation() {
        while (stack.last() !is ConversationKey && stack.last() !is TopLevelKey) stack.removeAt(stack.lastIndex)
    }

    /** Opens the viewer over the conversation of its chat; a viewer already on top is replaced. */
    fun openViewer(request: ViewerRequest) {
        if (stack.lastOrNull() is MediaViewerKey) stack.removeAt(stack.lastIndex)
        if (stack.lastOrNull() != ConversationKey(request.chat.value)) return
        stack.add(MediaViewerKey(request))
    }

    /** The picture-in-picture window was closed: its viewer goes too, with what is over it. */
    fun closeViewer() {
        val viewer = stack.indexOfFirst { it is MediaViewerKey }
        if (viewer >= 0) while (stack.size > viewer) stack.removeAt(stack.lastIndex)
    }

    /** Opens the forward screen over the chat it forwards from, or over that chat's viewer. */
    fun openForward(request: ForwardRequest) {
        val from = when (val top = stack.lastOrNull()) {
            is ConversationKey -> top.chatId
            is MediaViewerKey -> top.request.chat.value
            else -> null
        }
        if (from == request.from.value) stack.add(ForwardKey(request, ++openings))
    }

    fun openInfo(ref: MessageRef) {
        if (stack.lastOrNull() == ConversationKey(ref.chat.value)) stack.add(MessageInfoKey(ref, ++openings))
    }

    fun openSend(chat: ChatId) {
        if (stack.lastOrNull() == ConversationKey(chat.value)) stack.add(SendKey(chat, ++openings))
    }

    fun select(key: TopLevelKey) {
        if (stack.lastOrNull() == key) return
        stack.clear()
        stack.add(ChatsKey)
        if (key != ChatsKey) stack.add(key)
    }

    /** The way out of [key]'s screen. It takes taps until it is gone: a second one must not close what is under it. */
    fun leave(key: ShellKey) {
        if (top == key) back()
    }

    /** Pops the top destination; false when only Chats is left. */
    fun back(): Boolean {
        if (stack.size <= 1) return false
        stack.removeAt(stack.lastIndex)
        return true
    }
}

/** The ways out of a conversation (changes 016 to 028). */
class ConversationExits(
    val onBack: () -> Unit,
    val onOpenViewer: (ViewerRequest) -> Unit,
    val onForward: (ForwardRequest) -> Unit,
    val onInfo: (MessageRef) -> Unit,
    val onSend: () -> Unit = {}
)

private val NavBarRoom = 80.dp + 16.dp

/**
 * The app's main shell once linked (change 015): the four destinations under the floating nav bar. [chats] draws the
 * Chats destination with the nav bar's scroll connection and the room at the bottom the bar takes.
 */
@Composable
fun MainShell(
    viewModel: MainShellViewModel = hiltViewModel(),
    chats: @Composable (NestedScrollConnection, Dp, (ChatId) -> Unit) -> Unit = { scroll, bottom, open ->
        ChatsRoute(scroll, bottom, onOpenChat = open)
    },
    conversation: @Composable (String, Boolean, ConversationExits) -> Unit = { chatId, onTop, exits ->
        ConversationRoute(
            chatId,
            onTop,
            exits.onBack,
            exits.onOpenViewer,
            exits.onForward,
            exits.onInfo,
            exits.onSend
        )
    },
    viewer: @Composable (ViewerRequest, () -> Unit, (ForwardRequest) -> Unit) -> Unit =
        { request, onBack, onForward -> ShellViewer(request, onBack, onForward) },
    forward: @Composable (ForwardRequest, () -> Unit) -> Unit = { request, onDone -> ForwardRoute(request, onDone) },
    info: @Composable (MessageRef, () -> Unit) -> Unit = { ref, onBack -> MessageInfoRoute(ref, onBack) },
    send: @Composable (ChatId, () -> Unit) -> Unit = { chat, onDone -> SendRoute(chat.value, onDone) },
    pictureInPictureClosed: @Composable () -> Flow<Unit> = { hiltViewModel<PictureInPictureViewModel>().closed },
    voice: @Composable () -> ShellVoice = { hiltViewModel<ShellVoiceViewModel>().voice }
) {
    val closed = pictureInPictureClosed()
    LaunchedEffect(closed) { closed.collect { viewModel.closeViewer() } }
    val sounds = voice()
    LaunchedEffect(sounds) {
        sounds.openings.collect { opening ->
            when (opening) {
                is Opening.Open -> viewModel.open(opening.chat)
                Opening.ShowQuestion -> viewModel.showConversation()
            }
        }
    }
    val navBar = rememberZapNavBarState()
    val barRoom = NavBarRoom + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val playing by remember(sounds) { sounds.playback.map { it != null }.distinctUntilChanged() }
        .collectAsState(sounds.playback.value != null)
    val bottom = if (playing) barRoom + PlayerCardRoom else barRoom
    val items =
        listOf(
            ZapNavItem(ZapIcons.Chat, stringResource(R.string.nav_chats)),
            ZapNavItem(ZapIcons.DonutLarge, stringResource(R.string.nav_updates)),
            ZapNavItem(ZapIcons.Call, stringResource(R.string.nav_calls)),
            ZapNavItem(ZapIcons.Settings, stringResource(R.string.nav_settings))
        )
    val moves = rememberZapScreenTransitions()
    // A chat is a sub-screen: the short move from the side, which follows the back gesture (DESIGN §7, change 025).
    val fromTheSide =
        NavDisplay.transitionSpec { moves.forward() } +
            NavDisplay.popTransitionSpec { moves.back() } +
            NavDisplay.predictivePopTransitionSpec { moves.back() }
    // Tabs are side by side: they fade through (DESIGN §7, change 026).
    val throughEachOther =
        NavDisplay.transitionSpec { moves.fadeThrough() } +
            NavDisplay.popTransitionSpec { moves.fadeThrough() } +
            NavDisplay.predictivePopTransitionSpec { moves.fadeThrough() }
    // Two screens that fade through each other let what is behind them show: the app's colour, not the window's grey.
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        SharedTransitionLayout {
            val shared = this
            NavDisplay(
                backStack = viewModel.stack,
                onBack = { viewModel.back() },
                entryDecorators =
                    listOf(rememberSaveableStateHolderNavEntryDecorator(), rememberViewModelStoreNavEntryDecorator()),
                entryProvider =
                    entryProvider {
                        entry<ChatsKey>(metadata = throughEachOther) {
                            Shared(shared) { chats(navBar.connection, bottom) { viewModel.open(it) } }
                        }
                        entry<ConversationKey>(metadata = fromTheSide) { key ->
                            Shared(shared) {
                                val exits = remember(viewModel, key) {
                                    ConversationExits(
                                        { viewModel.leave(key) },
                                        viewModel::openViewer,
                                        viewModel::openForward,
                                        viewModel::openInfo,
                                        { viewModel.openSend(ChatId(key.chatId)) }
                                    )
                                }
                                conversation(key.chatId, viewModel.top == key, exits)
                            }
                        }
                        entry<MediaViewerKey> { key ->
                            Shared(shared) { viewer(key.request, { viewModel.leave(key) }, viewModel::openForward) }
                        }
                        entry<ForwardKey>({ "forward-${it.opening}" }, fromTheSide) { key ->
                            Shared(shared) { forward(key.request) { viewModel.leave(key) } }
                        }
                        entry<MessageInfoKey>({ "info-${it.opening}" }, fromTheSide) { key ->
                            Shared(shared) { info(key.ref) { viewModel.leave(key) } }
                        }
                        entry<SendKey>({ "send-${it.opening}" }, fromTheSide) { key ->
                            Shared(shared) { send(key.chat) { viewModel.leave(key) } }
                        }
                        entry<UpdatesKey>(metadata = throughEachOther) {
                            PlaceholderDestination(
                                stringResource(R.string.nav_updates),
                                ZapIcons.DonutLarge,
                                stringResource(R.string.placeholder_updates)
                            )
                        }
                        entry<CallsKey>(metadata = throughEachOther) {
                            PlaceholderDestination(
                                stringResource(R.string.nav_calls),
                                ZapIcons.Call,
                                stringResource(R.string.placeholder_calls)
                            )
                        }
                        entry<SettingsKey>(metadata = throughEachOther) {
                            PlaceholderDestination(
                                stringResource(R.string.nav_settings),
                                ZapIcons.Settings,
                                stringResource(R.string.placeholder_settings)
                            )
                        }
                    }
            )
        }
        PlayerCard(
            sounds,
            shown = viewModel.top is TopLevelKey,
            barHidden = navBar.hidden,
            Modifier.align(Alignment.BottomCenter).padding(bottom = barRoom)
        )
        FadingNavBar(
            shown = viewModel.top is TopLevelKey,
            items = items,
            selectedIndex = topLevelKeys.indexOf(viewModel.stack.last { it is TopLevelKey }),
            onSelect = { index ->
                navBar.hidden = false
                viewModel.select(topLevelKeys[index])
            },
            state = navBar,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }
}

/**
 * The nav bar, fading out as a chat opens and in once the owner is back (DESIGN §7). While it fades out it takes no
 * action: a tap on it does nothing, neither to the bar nor to the chat under it.
 */
@Suppress("LongParameterList")
@Composable
private fun FadingNavBar(
    shown: Boolean,
    items: List<ZapNavItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    state: ZapNavBarState,
    modifier: Modifier
) {
    val spec = zapEffects<Float>(ZapSpeed.Slow)
    AnimatedVisibility(shown, modifier, enter = fadeIn(spec), exit = fadeOut(spec)) {
        Box {
            ZapNavBar(
                items = items,
                selectedIndex = selectedIndex,
                onSelect = onSelect,
                modifier = if (shown) Modifier else Modifier.clearAndSetSemantics {},
                state = state
            )
            if (!shown && !state.hidden) Box(Modifier.matchParentSize().pointerInput(Unit) { dropTaps() })
        }
    }
}

private suspend fun PointerInputScope.dropTaps() {
    awaitPointerEventScope {
        while (true) awaitPointerEvent().changes.forEach { it.consume() }
    }
}

/** Hands the picture-in-picture window to the activity (change 019). */
@HiltViewModel
class PictureInPictureViewModel
@Inject
constructor(val pictureInPicture: PictureInPicture) : ViewModel() {
    val closed = pictureInPicture.closed
}

/** The viewer with the picture-in-picture window's state and requests. */
@Composable
private fun ShellViewer(request: ViewerRequest, onBack: () -> Unit, onForward: (ForwardRequest) -> Unit) {
    val pip: PictureInPictureViewModel = hiltViewModel()
    val active by pip.pictureInPicture.active.collectAsStateWithLifecycle()
    MediaViewerRoute(
        request,
        onBack,
        ViewerHooks(
            pipActive = active,
            onPip = pip.pictureInPicture::request,
            onEnterPip = pip.pictureInPicture::requestEnter,
            playPause = pip.pictureInPicture.playPause
        ),
        onForward
    )
}

/** Gives an entry's content the scopes its shared avatar needs (change 016). */
@Composable
private fun Shared(shared: SharedTransitionScope, content: @Composable () -> Unit) {
    val transition = ZapSharedTransition(shared, LocalNavAnimatedContentScope.current)
    CompositionLocalProvider(LocalZapSharedTransition provides transition, content = content)
}
