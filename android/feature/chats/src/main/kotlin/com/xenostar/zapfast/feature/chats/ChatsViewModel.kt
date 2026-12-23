package com.xenostar.zapfast.feature.chats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.xenostar.zapfast.core.data.ChatRepository
import com.xenostar.zapfast.core.data.ComposerRepository
import com.xenostar.zapfast.core.data.ConnectionStatus
import com.xenostar.zapfast.core.data.LinkRepository
import com.xenostar.zapfast.core.data.ZoneProvider
import com.xenostar.zapfast.core.data.connectionStatus
import com.xenostar.zapfast.core.model.ChatActivity
import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.ChatSummary
import com.xenostar.zapfast.core.model.CoreState
import com.xenostar.zapfast.core.model.LinkStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.scan
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** The sync as the subtitle shows it: running, and the largest figure seen since it last started. */
private data class SyncFigure(val running: Boolean = false, val shown: Int? = null)

/** The Chats screen's state (spec 015): the rows at the current minute, the subtitle and the pull. */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ChatsViewModel
@Inject
constructor(
    private val chats: ChatRepository,
    private val link: LinkRepository,
    private val composer: ComposerRepository,
    private val clock: Clock,
    private val zones: ZoneProvider,
    @param:ChatsDispatcher private val dispatcher: CoroutineDispatcher
) : ViewModel() {
    private val ticks = MutableStateFlow(0)
    private val refreshing = MutableStateFlow(false)

    /** What the list knows of its own past; it outlives the list, which leaves with each chat or tab (change 026). */
    val moves = RowMoves()

    /** The time and zone now, again at each minute boundary and at each [tick]. */
    private val now: Flow<Pair<Instant, ZoneId>> =
        ticks.flatMapLatest {
            flow {
                while (true) {
                    val at = Instant.now(clock)
                    emit(at to zones.zone())
                    delay(MINUTE_MS - Math.floorMod(at.toEpochMilli(), MINUTE_MS))
                }
            }
        }

    private val syncFigure: Flow<SyncFigure> =
        link.sync.scan(SyncFigure()) { before, sync ->
            when {
                !sync.running -> SyncFigure()
                !before.running -> SyncFigure(running = true)
                else -> SyncFigure(true, maxOf(before.shown ?: 0, sync.percent ?: before.shown ?: 0))
            }
        }

    // Always current, also while the list is not on screen: it must be right in the first frame when the owner comes
    // back (spec 026). So the rows are built off the main thread, away from whatever is on screen meanwhile.
    // The flows come by position in one list; their indices are named by the casts beside them.
    @Suppress("UNCHECKED_CAST", "MagicNumber")
    val state: StateFlow<ChatsUiState> =
        combine(
            listOf(
                chats.chats,
                chats.typing,
                link.state,
                link.usableNetwork,
                syncFigure,
                now,
                refreshing,
                composer.drafts,
                composer.blocked
            )
        ) {
            val list = it[0] as List<ChatSummary>?
            val typing = it[1] as Map<ChatId, ChatActivity>
            val (at, zone) = it[5] as Pair<Instant, ZoneId>
            val nowMs = at.toEpochMilli()
            val drafts = it[7] as Map<ChatId, String>
            val blocked = it[8] as Set<String>
            ChatsUiState(
                subtitle = subtitle(it[2] as CoreState, it[3] as Boolean, it[4] as SyncFigure),
                rows = list?.map { chat -> toRow(chat, typing[chat.id], nowMs, zone, drafts[chat.id], blocked) },
                refreshing = it[6] as Boolean
            )
        }.flowOn(dispatcher).stateIn(viewModelScope, SharingStarted.Eagerly, ChatsUiState())

    /** Re-reads the clock and the zone now (on resume, and when the phone's time, date or zone changes). */
    fun tick() {
        ticks.value++
    }

    /**
     * Pull to reconnect (F-CHL-14): with the core running and no sync, one `Reconnect` and the indicator until the
     * link has left Connected and come back with no sync running, or 10 s; otherwise nothing sent and 1 s.
     */
    fun onRefresh() {
        if (refreshing.value) return
        refreshing.value = true
        val core = link.state.value
        val canReconnect = core is CoreState.Running && core.link !is LinkStatus.Failed && !link.sync.value.running
        viewModelScope.launch {
            if (canReconnect) {
                chats.reconnect()
                withTimeoutOrNull(RECONNECT_WAIT) {
                    var left = false
                    combine(link.state, link.sync, ::Pair).first { (state, sync) ->
                        val connected = (state as? CoreState.Running)?.link == LinkStatus.Connected
                        if (!connected) left = true
                        left && connected && !sync.running
                    }
                }
            } else {
                delay(IDLE_PULL)
            }
            refreshing.value = false
        }
    }

    private fun subtitle(core: CoreState, usable: Boolean, sync: SyncFigure): ChatsSubtitle? =
        when (connectionStatus(core, usable)) {
            ConnectionStatus.CantConnect -> ChatsSubtitle.CantConnect
            ConnectionStatus.Connected -> if (sync.running) ChatsSubtitle.Syncing(sync.shown) else null
            ConnectionStatus.WaitingForNetwork -> ChatsSubtitle.WaitingForNetwork
            ConnectionStatus.Connecting -> ChatsSubtitle.Connecting
            ConnectionStatus.NotLinked, ConnectionStatus.LoggedOut -> null
        }

    private companion object {
        const val MINUTE_MS = 60_000L
        val RECONNECT_WAIT = 10.seconds
        val IDLE_PULL = 1.seconds
    }
}
