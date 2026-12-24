package com.xenostar.zapfast.feature.conversation.forward

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.xenostar.zapfast.core.data.ForwardRepository
import com.xenostar.zapfast.core.data.LinkRepository
import com.xenostar.zapfast.core.data.share.PickerRows
import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.ChatPicker
import com.xenostar.zapfast.core.model.CoreState
import com.xenostar.zapfast.core.model.ForwardRequest
import com.xenostar.zapfast.core.model.LinkStatus
import com.xenostar.zapfast.core.model.PickerRow
import com.xenostar.zapfast.core.model.Toggle
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The forward screen's state. [searching]: the title is a search field. */
data class ForwardUiState(
    val picker: ChatPicker = ChatPicker(),
    val searching: Boolean = false,
    val messages: Int = 1,
    /** A copy will carry "Forwarded". */
    val labelled: Boolean = false,
    val online: Boolean = false
) {
    /** The chosen chats, in the order they were chosen. */
    val chosen: List<PickerRow>
        get() = picker.ticked.mapNotNull { id -> picker.rows.orEmpty().firstOrNull { it.id == id } }

    override fun toString(): String =
        "ForwardUiState(picker=$picker, searching=$searching, messages=$messages, online=$online)"
}

/** What the screen does once. */
sealed interface ForwardEffect {
    /** One more than the [limit] was tapped. */
    data class OverLimit(val limit: Int) : ForwardEffect

    data object Offline : ForwardEffect

    /** Sent: the screen closes. */
    data object Sent : ForwardEffect
}

/** Choosing where messages go (spec 022, "Forward"). Nothing is sent before Send. */
@HiltViewModel(assistedFactory = ForwardViewModel.Factory::class)
class ForwardViewModel
@AssistedInject
constructor(
    @Assisted private val request: ForwardRequest,
    rows: PickerRows,
    private val forwards: ForwardRepository,
    link: LinkRepository
) : ViewModel() {
    @AssistedFactory
    interface Factory {
        fun create(request: ForwardRequest): ForwardViewModel
    }

    private val picker = MutableStateFlow(ChatPicker())
    private val searching = MutableStateFlow(false)

    /** Send was taken: the screen takes taps until it is gone, and a second one must not send again. */
    private var sent = false
    private val effectChannel = Channel<ForwardEffect>(Channel.BUFFERED)
    val effects: Flow<ForwardEffect> = effectChannel.receiveAsFlow()

    val state: StateFlow<ForwardUiState> =
        combine(picker, searching, link.state) { chats, search, core ->
            ForwardUiState(
                picker = chats,
                searching = search,
                messages = request.ids.size,
                labelled = request.labelled,
                online = (core as? CoreState.Running)?.link == LinkStatus.Connected
            )
        }.stateIn(viewModelScope, SharingStarted.Eagerly, ForwardUiState())

    init {
        viewModelScope.launch { rows.rows.collect { list -> picker.update { it.withRows(list) } } }
        viewModelScope.launch {
            val limit = forwards.limit(request.from, request.ids)
            picker.update { it.copy(cap = limit) }
        }
    }

    fun onToggle(chat: ChatId) {
        val (next, did) = picker.value.toggle(chat)
        picker.value = next
        if (did == Toggle.AtCap) next.cap?.let { effectChannel.trySend(ForwardEffect.OverLimit(it)) }
    }

    fun onSearch(query: String) = picker.update { it.search(query) }

    fun onSearching(on: Boolean) {
        searching.value = on
        if (!on) onSearch("")
    }

    fun onSend() {
        val to = picker.value.ticked
        when {
            sent || to.isEmpty() -> Unit

            !state.value.online -> effectChannel.trySend(ForwardEffect.Offline)

            else -> {
                sent = true
                forwards.forward(request.from, request.ids, to)
                effectChannel.trySend(ForwardEffect.Sent)
            }
        }
    }
}
