package com.xenostar.zapfast.feature.chats

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.xenostar.zapfast.core.designsystem.component.EmptyState
import com.xenostar.zapfast.core.designsystem.component.ZapLargeTitleBar
import com.xenostar.zapfast.core.designsystem.component.ZapLargeTitleBarState
import com.xenostar.zapfast.core.designsystem.component.ZapPullToRefreshBox
import com.xenostar.zapfast.core.designsystem.component.rememberZapLargeTitleBarState
import com.xenostar.zapfast.core.designsystem.expressive.ZapContainedLoadingIndicator
import com.xenostar.zapfast.core.designsystem.expressive.ZapLoadingIndicator
import com.xenostar.zapfast.core.designsystem.generated.ZapIcons
import com.xenostar.zapfast.core.designsystem.icons.painter
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme
import com.xenostar.zapfast.core.model.ChatId

/**
 * The Chats destination with its view model (change 015). [navBarScroll] is the nav bar's scroll connection and
 * [bottomPadding] the room the nav bar takes. [onOpenChat] opens a chat (change 016).
 */
@Composable
fun ChatsRoute(
    navBarScroll: NestedScrollConnection,
    bottomPadding: Dp,
    onOpenChat: (ChatId) -> Unit,
    viewModel: ChatsViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var is24Hour by remember { mutableStateOf(DateFormat.is24HourFormat(context)) }
    LifecycleResumeEffect(viewModel) {
        is24Hour = DateFormat.is24HourFormat(context)
        viewModel.tick()
        onPauseOrDispose {}
    }
    val tick by rememberUpdatedState({
        is24Hour = DateFormat.is24HourFormat(context)
        viewModel.tick()
    })
    DisposableEffect(context) {
        val receiver =
            object : BroadcastReceiver() {
                override fun onReceive(context: Context, intent: Intent) = tick()
            }
        val filter =
            IntentFilter().apply {
                addAction(Intent.ACTION_TIME_CHANGED)
                addAction(Intent.ACTION_DATE_CHANGED)
                addAction(Intent.ACTION_TIMEZONE_CHANGED)
            }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        onDispose { context.unregisterReceiver(receiver) }
    }
    ChatsScreen(
        state = state,
        is24Hour = is24Hour,
        onRefresh = viewModel::onRefresh,
        titleBarState = rememberZapLargeTitleBarState(),
        listState = rememberLazyListState(),
        navBarScroll = navBarScroll,
        bottomPadding = bottomPadding,
        onOpenChat = onOpenChat,
        moves = viewModel.moves
    )
}

/** The chat list (spec 015): the large title with the connection subtitle, pull to reconnect, and the rows. */
@Composable
fun ChatsScreen(
    state: ChatsUiState,
    is24Hour: Boolean,
    onRefresh: () -> Unit,
    titleBarState: ZapLargeTitleBarState,
    listState: LazyListState,
    navBarScroll: NestedScrollConnection,
    bottomPadding: Dp,
    modifier: Modifier = Modifier,
    onOpenChat: (ChatId) -> Unit = {},
    moves: RowMoves = remember { RowMoves() }
) {
    Surface(modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize()) {
            val subtitle = state.subtitle
            ZapLargeTitleBar(
                stringResource(R.string.chats_title),
                titleBarState,
                subtitle =
                    if (subtitle != null) {
                        { iconSize -> SubtitleLine(subtitle, iconSize) }
                    } else {
                        null
                    }
            )
            ZapPullToRefreshBox(
                refreshing = state.refreshing,
                onRefresh = onRefresh,
                modifier = Modifier.weight(1f)
            ) {
                val scroll = Modifier.nestedScroll(navBarScroll).nestedScroll(titleBarState.nestedScrollConnection)
                val rows = state.rows
                when {
                    rows == null ->
                        Box(
                            Modifier.fillMaxSize().padding(bottom = bottomPadding),
                            contentAlignment = Alignment.Center
                        ) {
                            ZapLoadingIndicator()
                        }

                    rows.isEmpty() ->
                        Box(
                            scroll.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = bottomPadding),
                            contentAlignment = Alignment.Center
                        ) {
                            EmptyState(
                                ZapIcons.Chat,
                                stringResource(R.string.chats_empty_title),
                                stringResource(R.string.chats_empty_body),
                                Modifier.padding(top = 48.dp)
                            )
                        }

                    else -> {
                        val locale = LocalConfiguration.current.locales[0]
                        val yesterday = stringResource(R.string.chats_yesterday)
                        val formats = remember(locale, is24Hour, yesterday) { TimeFormats(locale, is24Hour, yesterday) }
                        val still = state.subtitle is ChatsSubtitle.Syncing || ZapTheme.state.reduceMotion
                        val drawn = rememberDrawnRows(rows, moves, listState, still)
                        val background = MaterialTheme.colorScheme.background
                        LazyColumn(
                            scroll.fillMaxSize(),
                            state = listState,
                            contentPadding = PaddingValues(bottom = bottomPadding)
                        ) {
                            items(drawn.rows, key = { it.id.value }) { row ->
                                val move = Modifier.rowMove(this, row.id.value, drawn, background)
                                ChatRow(row, formats, move) { onOpenChat(row.id) }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** The subtitle's line: an indicator (or the error icon for "Can't connect") and the words. */
@Composable
private fun SubtitleLine(subtitle: ChatsSubtitle, iconSize: Dp) {
    val text =
        when (subtitle) {
            ChatsSubtitle.CantConnect -> stringResource(R.string.chats_cant_connect)

            is ChatsSubtitle.Syncing ->
                subtitle.percent?.let { stringResource(R.string.chats_syncing_percent, it) }
                    ?: stringResource(R.string.chats_syncing)

            ChatsSubtitle.WaitingForNetwork -> stringResource(R.string.chats_waiting_for_network)

            ChatsSubtitle.Connecting -> stringResource(R.string.chats_connecting)
        }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (subtitle == ChatsSubtitle.CantConnect) {
            Icon(ZapIcons.Error.painter(), null, Modifier.size(iconSize), tint = MaterialTheme.colorScheme.error)
        } else {
            ZapContainedLoadingIndicator(Modifier.size(iconSize))
        }
        Text(text, maxLines = 1)
    }
}
