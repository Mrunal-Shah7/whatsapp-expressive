package com.xenostar.zapfast.feature.chats

import androidx.compose.runtime.Immutable
import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.ContentKind
import com.xenostar.zapfast.core.model.Receipt

/** What the Chats screen shows (change 015): the subtitle, the rows (null before the first list), the pull. */
@Immutable
data class ChatsUiState(
    val subtitle: ChatsSubtitle? = null,
    val rows: List<ChatRowUi>? = null,
    val refreshing: Boolean = false
) {
    override fun toString(): String = "ChatsUiState(subtitle=$subtitle, rows=${rows?.size}, refreshing=$refreshing)"
}

/** The connection subtitle under the title (spec 015, "The connection subtitle"). */
sealed interface ChatsSubtitle {
    data object CantConnect : ChatsSubtitle

    data class Syncing(val percent: Int?) : ChatsSubtitle

    data object WaitingForNetwork : ChatsSubtitle

    data object Connecting : ChatsSubtitle
}

/** One row, ready to draw. The text form hides the name and the preview. */
@Immutable
data class ChatRowUi(
    val id: ChatId,
    val name: String,
    val time: TimeLabel?,
    val unread: Badge?,
    val muted: Boolean,
    val pinned: Boolean,
    val disappearing: Boolean,
    val preview: Preview
) {
    override fun toString(): String =
        "ChatRowUi(time=$time, unread=$unread, muted=$muted, pinned=$pinned, disappearing=$disappearing, " +
            "preview=${preview::class.simpleName})"
}

/** The row's second line. */
sealed interface Preview {
    data class Text(val receipt: Receipt?, val content: ContentKind?, val prefix: Prefix?, val text: String) : Preview {
        override fun toString(): String = "Text(receipt=$receipt, content=$content)"
    }

    data object Typing : Preview

    data object Recording : Preview

    data object Empty : Preview

    /** The chat's stored draft, its first line (change 018). */
    data class Draft(val text: String) : Preview {
        override fun toString(): String = "Draft"
    }
}

/** Who sent a group's last message. */
sealed interface Prefix {
    data object You : Prefix

    data class Sender(val name: String) : Prefix {
        override fun toString(): String = "Sender(<redacted>)"
    }
}

/** The unread badge; its colour comes from whether the chat is muted. */
sealed interface Badge {
    data class Count(val n: Int) : Badge

    data object Dot : Badge
}
