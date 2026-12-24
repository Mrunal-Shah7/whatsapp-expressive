package com.xenostar.zapfast.feature.conversation.forward

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.xenostar.zapfast.core.designsystem.component.ChosenChat
import com.xenostar.zapfast.core.designsystem.component.PickRow
import com.xenostar.zapfast.core.designsystem.component.SendBar
import com.xenostar.zapfast.core.designsystem.expressive.ZapIconButton
import com.xenostar.zapfast.core.designsystem.expressive.ZapLoadingIndicator
import com.xenostar.zapfast.core.designsystem.generated.ZapIcons
import com.xenostar.zapfast.core.designsystem.haptics.ZapHaptic
import com.xenostar.zapfast.core.designsystem.haptics.rememberZapHaptics
import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.ForwardRequest
import com.xenostar.zapfast.feature.conversation.R
import kotlinx.coroutines.flow.collectLatest

internal const val FORWARD_SEARCH_TAG = "forward-search"

/** What the owner does on the forward screen. */
class ForwardCallbacks(
    val onClose: () -> Unit = {},
    val onToggle: (ChatId) -> Unit = {},
    val onSearching: (Boolean) -> Unit = {},
    val onSearch: (String) -> Unit = {},
    val onSend: () -> Unit = {}
)

/** Choosing where [request] goes (DESIGN Forward), with its view model; [onDone] leaves, sent or not. */
@Composable
fun ForwardRoute(request: ForwardRequest, onDone: () -> Unit) {
    ForwardRoute(hiltViewModel<ForwardViewModel, ForwardViewModel.Factory> { it.create(request) }, onDone)
}

/** The screen on a [viewModel] made elsewhere, for tests without Hilt. */
@Composable
internal fun ForwardRoute(viewModel: ForwardViewModel, onDone: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbars = remember { SnackbarHostState() }
    val resources = LocalResources.current
    val haptics by rememberUpdatedState(rememberZapHaptics())
    val latestDone by rememberUpdatedState(onDone)
    LaunchedEffect(viewModel) {
        viewModel.effects.collectLatest { effect ->
            val words = when (effect) {
                ForwardEffect.Sent -> return@collectLatest latestDone()

                ForwardEffect.Offline -> resources.getString(R.string.conv_away)

                is ForwardEffect.OverLimit ->
                    resources.getQuantityString(R.plurals.fwd_limit, effect.limit, effect.limit)
            }
            haptics(ZapHaptic.Reject)
            snackbars.showSnackbar(words)
        }
    }
    ForwardScreen(
        state,
        ForwardCallbacks(
            onClose = onDone,
            onToggle = viewModel::onToggle,
            onSearching = viewModel::onSearching,
            onSearch = viewModel::onSearch,
            onSend = viewModel::onSend
        ),
        snackbars = snackbars
    )
}

/** The title with the count, the chosen chats, the chats to choose from and the bar that sends (DESIGN Forward). */
@Composable
fun ForwardScreen(
    state: ForwardUiState,
    callbacks: ForwardCallbacks,
    modifier: Modifier = Modifier,
    snackbars: SnackbarHostState = remember { SnackbarHostState() }
) {
    val chosen = state.chosen
    val latest by rememberUpdatedState(callbacks)
    BackHandler(enabled = state.searching) { latest.onSearching(false) }
    var barHeight by remember { mutableIntStateOf(0) }
    val room = with(LocalDensity.current) { if (chosen.isEmpty()) 0.dp else barHeight.toDp() }
    Box(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).imePadding()) {
        Column(Modifier.fillMaxSize()) {
            Header(state, callbacks)
            if (chosen.isNotEmpty()) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(chosen, key = { it.id.value }) { row ->
                        ChosenChat(
                            row.id.value,
                            row.name,
                            stringResource(R.string.fwd_remove, row.name),
                            { callbacks.onToggle(row.id) },
                            Modifier.animateItem()
                        )
                    }
                }
            }
            Chats(state, callbacks, PaddingValues(bottom = room + 16.dp))
        }
        if (chosen.isNotEmpty()) {
            val count = pluralStringResource(R.plurals.fwd_messages, state.messages, state.messages)
            SendBar(
                names = chosen.joinToString(", ") { it.name },
                detail = if (state.labelled) stringResource(R.string.fwd_labelled, count) else count,
                send = pluralStringResource(R.plurals.fwd_send, chosen.size, chosen.size),
                dimmed = !state.online,
                onSend = callbacks.onSend,
                modifier =
                    Modifier
                        .align(Alignment.BottomCenter)
                        .onSizeChanged { barHeight = it.height }
                        .navigationBarsPadding()
                        .padding(12.dp)
            )
        }
        SnackbarHost(snackbars, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = room))
    }
}

@Composable
private fun Header(state: ForwardUiState, callbacks: ForwardCallbacks) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().statusBarsPadding().heightIn(min = 72.dp).padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (state.searching) {
            ZapIconButton(
                ZapIcons.ArrowBack,
                stringResource(R.string.fwd_search_close),
                { callbacks.onSearching(false) },
                tint = colors.onSurface
            )
            SearchField(state.picker.query, callbacks.onSearch, Modifier.weight(1f).padding(horizontal = 12.dp))
            return@Row
        }
        ZapIconButton(ZapIcons.Close, stringResource(R.string.fwd_close), callbacks.onClose, tint = colors.onSurface)
        Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
            Text(
                stringResource(R.string.fwd_title),
                Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleLarge,
                color = colors.onSurface
            )
            state.picker.cap?.let { limit ->
                Text(
                    stringResource(R.string.fwd_selected, state.picker.ticked.size, limit),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant
                )
            }
        }
        ZapIconButton(
            ZapIcons.Search,
            stringResource(R.string.fwd_search),
            { callbacks.onSearching(true) },
            tint = colors.onSurface
        )
    }
}

@Composable
private fun SearchField(query: String, onQuery: (String) -> Unit, modifier: Modifier) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(focus) { focus.requestFocus() }
    val hint = stringResource(R.string.fwd_search)
    val colors = MaterialTheme.colorScheme
    val style = MaterialTheme.typography.titleMedium.copy(color = colors.onSurface)
    BasicTextField(
        query,
        onQuery,
        modifier.focusRequester(focus).testTag(FORWARD_SEARCH_TAG).semantics { contentDescription = hint },
        textStyle = style,
        singleLine = true,
        cursorBrush = SolidColor(colors.primary),
        decorationBox = { field ->
            if (query.isEmpty()) Text(hint, style = style, color = colors.onSurfaceVariant)
            field()
        }
    )
}

@Composable
private fun Chats(state: ForwardUiState, callbacks: ForwardCallbacks, room: PaddingValues) {
    val picker = state.picker
    val rows = picker.rows
    val visible = remember(picker) { picker.visible() }
    when {
        rows == null -> Note { ZapLoadingIndicator() }

        rows.isEmpty() -> Note { Words(stringResource(R.string.fwd_none)) }

        visible.isEmpty() -> Note { Words(stringResource(R.string.fwd_no_results, picker.query.trim())) }

        else -> LazyColumn(Modifier.fillMaxSize(), contentPadding = room) {
            item(key = "recent") {
                Text(
                    stringResource(R.string.fwd_recent),
                    Modifier.padding(horizontal = 24.dp, vertical = 8.dp).semantics { heading() },
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            items(visible, key = { it.id.value }) { row ->
                PickRow(
                    row.id.value,
                    row.name,
                    row.members?.let { pluralStringResource(R.plurals.fwd_members, it, it) },
                    checked = row.id in picker.ticked,
                    enabled = picker.cap != null,
                    onToggle = { callbacks.onToggle(row.id) }
                )
            }
        }
    }
}

@Composable
private fun Note(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) { content() }
}

@Composable
private fun Words(text: String) = Text(
    text,
    style = MaterialTheme.typography.bodyLarge,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    textAlign = TextAlign.Center
)
