package com.xenostar.zapfast.feature.conversation

import com.xenostar.zapfast.core.data.Names
import com.xenostar.zapfast.core.model.ChatActivity
import com.xenostar.zapfast.core.model.ChatKind
import com.xenostar.zapfast.core.model.ChatSummary
import com.xenostar.zapfast.core.model.Contact
import com.xenostar.zapfast.core.model.Presence

/** What the people in a chat look like right now: names, presence, own ids, typists. */
internal data class People(
    val contacts: Map<String, Contact>,
    val presence: Map<String, Presence>,
    val ownIds: Set<String>,
    val typists: Map<String, ChatActivity>
)

/** What stands under the chat's name (spec 016): who types, who is there, or the members. */
// One branch for each thing it can say.
@Suppress("CyclomaticComplexMethod")
internal fun statusLine(chat: ChatSummary?, id: String, who: People, online: Boolean, names: Names): StatusLine {
    val group = chat?.kind == ChatKind.Group
    val self = id in who.ownIds
    val presence = who.presence[id]
    val typists = who.typists.filterKeys { it !in who.ownIds }
    return when {
        self || !online -> StatusLine.None

        group && typists.size >= 2 -> StatusLine.Several(typists.size)

        group && typists.isNotEmpty() -> {
            val (id, activity) = typists.entries.first()
            if (activity == ChatActivity.Recording) {
                StatusLine.Recording(names.member(id))
            } else {
                StatusLine.Typing(names.member(id))
            }
        }

        group -> chat.members.takeIf { it.isNotEmpty() }?.let { StatusLine.Members(names.membersLine(it)) }
            ?: StatusLine.None

        typists.values.any { it == ChatActivity.Recording } -> StatusLine.Recording(null)

        typists.isNotEmpty() -> StatusLine.Typing(null)

        presence?.online == true -> StatusLine.Online

        presence?.lastSeenMs != null -> StatusLine.LastSeenAt(presence.lastSeenMs!!)

        else -> StatusLine.None
    }
}
