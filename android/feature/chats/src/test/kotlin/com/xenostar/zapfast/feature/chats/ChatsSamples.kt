package com.xenostar.zapfast.feature.chats

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.unit.dp
import com.xenostar.zapfast.core.designsystem.component.ZapLargeTitleBarState
import com.xenostar.zapfast.core.designsystem.component.rememberZapLargeTitleBarState
import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.samples.SampleChats

/** The mock's rows at the mock's "now" (DESIGN §12). */
internal val sampleRows: List<ChatRowUi> =
    SampleChats.chats.map { toRow(it, SampleChats.typing[it.id], SampleChats.NOW.toEpochMilli(), SampleChats.ZONE) }

internal val noScroll = object : NestedScrollConnection {
    override fun onPreScroll(available: Offset, source: NestedScrollSource) = Offset.Zero
}

/** The screen as the shell shows it, with room for the nav bar at the bottom. */
@Composable
internal fun SampleChatsScreen(
    state: ChatsUiState,
    titleBarState: ZapLargeTitleBarState = rememberZapLargeTitleBarState(),
    onRefresh: () -> Unit = {},
    onOpenChat: (ChatId) -> Unit = {},
    listState: LazyListState = rememberLazyListState(),
    moves: RowMoves = remember { RowMoves() }
) = ChatsScreen(
    state = state,
    is24Hour = true,
    onRefresh = onRefresh,
    titleBarState = titleBarState,
    listState = listState,
    navBarScroll = noScroll,
    bottomPadding = 96.dp,
    onOpenChat = onOpenChat,
    moves = moves
)
