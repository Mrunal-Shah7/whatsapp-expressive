package com.xenostar.zapfast.core.model

/** A chat that can be picked; [members] is a group's member count, null for a person. */
data class PickerRow(val id: ChatId, val name: String, val members: Int? = null) {
    override fun toString(): String = "PickerRow(members=$members)"
}

/** What a tap on a chat did. */
enum class Toggle {
    Ticked,
    Unticked,

    /** As many are ticked as may be; nothing changed. */
    AtCap,

    /** How many may be ticked is not known yet; nothing changed. */
    NotReady
}

/**
 * The state of picking chats to send to (plan 030, built by change 022): forward's screen and the share sheet's. The
 * [rows] are writable chats already, null until the chat list is known; [first] goes on top; [cap] is how many may be
 * ticked, null until that is known.
 */
data class ChatPicker(
    val rows: List<PickerRow>? = null,
    val query: String = "",
    val ticked: List<ChatId> = emptyList(),
    val first: ChatId? = null,
    val cap: Int? = null
) {
    /** The chat list changed: a chat that is gone loses its tick. */
    fun withRows(rows: List<PickerRow>?): ChatPicker {
        val there = rows?.mapTo(HashSet()) { it.id } ?: return copy(rows = null)
        return copy(rows = rows, ticked = ticked.filter { it in there })
    }

    /** Ticks are kept across searches. */
    fun search(query: String): ChatPicker = copy(query = query)

    fun toggle(chat: ChatId): Pair<ChatPicker, Toggle> = when {
        chat in ticked -> copy(ticked = ticked - chat) to Toggle.Unticked
        cap == null -> this to Toggle.NotReady
        ticked.size >= cap -> this to Toggle.AtCap
        else -> copy(ticked = ticked + chat) to Toggle.Ticked
    }

    fun visible(): List<PickerRow> {
        val found = rows.orEmpty().filter { ChatSearch.matches(it.name, query) }
        return found.filter { it.id == first } + found.filter { it.id != first }
    }

    override fun toString(): String = "ChatPicker(rows=${rows?.size}, ticked=${ticked.size}, cap=$cap)"
}
