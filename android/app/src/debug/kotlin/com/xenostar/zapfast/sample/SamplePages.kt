package com.xenostar.zapfast.sample

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.ui.NavDisplay
import com.xenostar.zapfast.core.designsystem.component.ShapeAvatar
import com.xenostar.zapfast.core.designsystem.component.ZapStatus
import com.xenostar.zapfast.core.designsystem.component.ZapStatusIndicator
import com.xenostar.zapfast.core.designsystem.component.rememberZapLargeTitleBarState
import com.xenostar.zapfast.core.designsystem.expressive.ZapButton
import com.xenostar.zapfast.core.designsystem.expressive.ZapButtonSize
import com.xenostar.zapfast.core.designsystem.expressive.ZapButtonStyle
import com.xenostar.zapfast.core.designsystem.expressive.ZapIconButton
import com.xenostar.zapfast.core.designsystem.expressive.ZapTonalIconButton
import com.xenostar.zapfast.core.designsystem.generated.ZapIcons
import com.xenostar.zapfast.core.designsystem.motion.rememberZapScreenTransitions
import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.samples.SampleChats
import com.xenostar.zapfast.feature.chats.ChatsScreen
import com.xenostar.zapfast.feature.chats.ChatsUiState
import com.xenostar.zapfast.feature.chats.toRow
import com.xenostar.zapfast.feature.mediaviewer.ViewerHooks
import com.xenostar.zapfast.feature.mediaviewer.ViewerItem
import com.xenostar.zapfast.feature.mediaviewer.ViewerScreen
import com.xenostar.zapfast.feature.mediaviewer.ViewerUiState
import com.xenostar.zapfast.feature.onboarding.link.LinkActions
import com.xenostar.zapfast.feature.onboarding.link.LinkScreen
import com.xenostar.zapfast.feature.onboarding.link.LinkStatusLine
import com.xenostar.zapfast.feature.onboarding.link.LinkUiState
import com.xenostar.zapfast.feature.onboarding.link.ShownCode
import com.xenostar.zapfast.shell.MainShell
import com.xenostar.zapfast.shell.MainShellViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

internal const val PAGE_CHATS = "chats"
private const val ROUNDS = 8
private const val LINK_DELAY_MILLIS = 3_000L
private const val CODE_SECONDS = 180

/** One of the host's pages (plan 023); an unknown name is Chats. Whatever is typed or tapped is forgotten on close. */
@Composable
internal fun SamplePage(page: String, files: SampleFiles, events: Flow<String>, onExit: () -> Unit) = when (page) {
    "conversation" -> SampleConversationPage(remember { SampleConversation(group = false) }, events, onExit)
    "group" -> SampleConversationPage(remember { SampleConversation(group = true) }, events, onExit)
    "link" -> LinkPage(onExit)
    "viewer" -> ViewerPage(files.album, onExit)
    "player" -> ViewerPage(listOf(files.video), onExit)
    "motion" -> MotionPage()
    else -> ChatsPage(events)
}

/** The sample chats [ROUNDS] times over, so the list scrolls; the list needs each ID once. */
private val manyRows =
    (0 until ROUNDS).flatMap { round ->
        SampleChats.chats.map {
            val copy = it.copy(id = ChatId("${it.id.value}-$round"))
            toRow(copy, SampleChats.typing[it.id], SampleChats.NOW.toEpochMilli(), SampleChats.ZONE)
        }
    }

/** The app's own shell, without Hilt: the sample chats, and Maya's messages under whichever row was tapped. */
@Composable
private fun ChatsPage(events: Flow<String>) {
    val shell = remember { MainShellViewModel() }
    val chat = remember { SampleConversation(group = false) }
    MainShell(
        shell,
        chats = { scroll, bottom, open ->
            ChatsScreen(
                state = ChatsUiState(rows = manyRows),
                is24Hour = true,
                onRefresh = {},
                titleBarState = rememberZapLargeTitleBarState(),
                listState = rememberLazyListState(),
                navBarScroll = scroll,
                bottomPadding = bottom,
                onOpenChat = open
            )
        },
        conversation = { id, _, onBack, _ ->
            SampleConversationPage(chat, events, onBack, id, manyRows.first { it.id.value == id }.name)
        },
        viewer = { _, _ -> },
        pictureInPictureClosed = { emptyFlow() }
    )
}

@Composable
private fun Named(name: String, content: @Composable () -> Unit = {}) =
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("$name page", style = MaterialTheme.typography.headlineSmall)
            content()
        }
    }

/** Link, waiting for a code; "Get code" shows a made-up one and, a little later, the linked state. */
@Composable
private fun LinkPage(onExit: () -> Unit) {
    var state by remember {
        mutableStateOf(LinkUiState(number = "5550001111", status = LinkStatusLine.Waiting, ready = true))
    }
    LaunchedEffect(state.code) {
        if (state.code == null) return@LaunchedEffect
        delay(LINK_DELAY_MILLIS)
        state = state.copy(status = LinkStatusLine.Linked)
    }
    LinkScreen(
        state,
        LinkActions(
            onBack = onExit,
            onTab = { state = state.copy(tab = it) },
            onCountry = { state = state.copy(country = it) },
            onOtherCode = { state = state.copy(otherCode = it) },
            onNumber = { state = state.copy(number = it) },
            onGetCode = { state = state.copy(code = ShownCode("ZAPFAST0", CODE_SECONDS)) }
        )
    )
}

@Composable
private fun ViewerPage(items: List<ViewerItem>, onExit: () -> Unit) = ViewerScreen(
    ViewerUiState(items = items, current = items.first().id),
    startMs = 0L,
    onBack = onExit,
    onDownload = {},
    onOpenWith = {},
    // The status bar stays hidden, whatever the viewer's own bars do.
    hooks = ViewerHooks(ownsSystemBars = false)
)

/** What no built screen shows yet: the hero, the status morph, every button and the two screen transitions. */
@Composable
private fun MotionPage() = Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
    var done by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        ShapeAvatar("maya", "Maya Rodriguez", 148.dp, hero = true)
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            ZapStatusIndicator(if (done) ZapStatus.Done else ZapStatus.Loading, size = 72.dp)
            ZapButton({ done = !done }, style = ZapButtonStyle.Tonal) { Text("Morph") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            ZapButton({}) { Text("Small") }
            ZapButton({}, size = ZapButtonSize.Medium, style = ZapButtonStyle.Tonal) { Text("Medium") }
            ZapIconButton(
                ZapIcons.Close,
                "Close",
                {},
                container = MaterialTheme.colorScheme.surfaceContainerHighest
            )
            ZapTonalIconButton(ZapIcons.Settings, "Tonal", {})
        }
        ZapButton({}, Modifier.fillMaxWidth(), ZapButtonSize.Primary) { Text("Primary") }
        Transitions(Modifier.fillMaxWidth().height(300.dp))
    }
}

private enum class Place { First, Second, Sub }

/** Two tabs that fade through and a sub-screen on the shared X axis: each entry names its own transition. */
@Composable
private fun Transitions(modifier: Modifier) {
    val stack = remember { mutableStateListOf(Place.First) }

    // A second tap while a screen is leaving must not empty the stack.
    fun back() {
        if (stack.size > 1) stack.removeAt(stack.lastIndex)
    }
    val moves = rememberZapScreenTransitions()
    val through =
        NavDisplay.transitionSpec { moves.fadeThrough() } +
            NavDisplay.popTransitionSpec { moves.fadeThrough() } +
            NavDisplay.predictivePopTransitionSpec { moves.fadeThrough() }
    val axis =
        NavDisplay.transitionSpec { moves.forward() } +
            NavDisplay.popTransitionSpec { moves.back() } +
            NavDisplay.predictivePopTransitionSpec { moves.back() }
    NavDisplay(
        backStack = stack,
        modifier = modifier,
        onBack = ::back,
        entryProvider =
            entryProvider {
                entry(Place.First) {
                    Named("First") {
                        ZapButton({ stack.add(Place.Second) }) { Text("Second tab") }
                        ZapButton({ stack.add(Place.Sub) }) { Text("Open sub-screen") }
                    }
                }
                entry(Place.Second, metadata = through) {
                    Named("Second") { ZapButton(::back) { Text("First tab") } }
                }
                entry(Place.Sub, metadata = axis) {
                    Named("Sub") {
                        ZapIconButton(ZapIcons.ArrowBack, "Back from sub-screen", ::back)
                    }
                }
            }
    )
}
