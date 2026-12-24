package com.xenostar.zapfast.feature.conversation

/** The top bar's status line (spec 016, "Top bar"). */
sealed interface StatusLine {
    data object None : StatusLine

    data object Online : StatusLine

    data class LastSeenAt(val ms: Long) : StatusLine

    /** Someone types: [who] in a group, null in a 1:1 chat. */
    data class Typing(val who: String?) : StatusLine

    data class Recording(val who: String?) : StatusLine

    /** Two or more members type. */
    data class Several(val count: Int) : StatusLine

    data class Members(val text: String) : StatusLine
}

/** Where the list opens: at the newest message, or with the unread divider near the top. */
sealed interface OpenAt {
    data object Newest : OpenAt

    data class Divider(val id: String) : OpenAt
}

/**
 * One stretch of time in which the chat is on screen (change 025): [number] is new each time it comes there, [sinceMs]
 * is when, to the second below. Only what happens within one rises, pops or buzzes.
 */
data class Session(val number: Int, val sinceMs: Long)

/** The conversation screen's state. [items] are newest first; [openAt] is set once, when the opening pages are in. */
data class ConversationUiState(
    val title: String = "",
    val avatarId: String = "",
    val group: Boolean = false,
    val online: Boolean = false,
    val status: StatusLine = StatusLine.None,
    val items: List<ConvItem> = emptyList(),
    val openAt: OpenAt? = null,
    val jumpCount: Int = 0,
    val loaded: Boolean = false,
    /** Null while the chat is not on screen. */
    val session: Session? = null
) {
    override fun toString(): String =
        "ConversationUiState(group=$group, items=${items.size}, openAt=${openAt != null}, loaded=$loaded)"
}
