package com.xenostar.zapfast.core.data.voice

import com.xenostar.zapfast.core.data.ConversationRepository
import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.ChatMessage
import com.xenostar.zapfast.core.model.MediaKind
import com.xenostar.zapfast.core.model.MessageContent
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.mapNotNull

/**
 * The voice notes that play one after the other (spec 029, "Following on"). While one plays it holds the chat's window,
 * so the run goes on after the owner left the chat; the chat is not marked read by that.
 */
class VoiceRun
@Inject
constructor(private val conversations: ConversationRepository) {
    private var held: ChatId? = null

    fun hold(chat: ChatId) {
        if (held == chat) return
        letGo()
        held = chat
        conversations.open(chat)
    }

    fun letGo() {
        held?.let(conversations::close)
        held = null
    }

    /** What follows [id] now, and again whenever that changes. Says nothing while [id] is not in the window. */
    fun after(chat: ChatId, id: String): Flow<Next> = conversations.conversation(chat)
        .mapNotNull { next(it.messages, id) }
        .distinctUntilChanged()

    /** [message] null ends the run. */
    data class Next(val message: ChatMessage?)

    companion object {
        /** The next unplayed voice note after [id]: own and played ones are passed over, anything else ends the run. */
        fun next(messages: List<ChatMessage>, id: String): Next? {
            val at = messages.indexOfFirst { it.id == id }
            if (at < 0) return null
            val following = messages.asSequence().drop(at + 1)
                .takeWhile { (it.content as? MessageContent.Media)?.kind == MediaKind.Voice }
                .firstOrNull { !it.fromMe && (it.content as MessageContent.Media).voice?.played != true }
            return Next(following)
        }
    }
}
