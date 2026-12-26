package com.xenostar.zapfast.feature.conversation.info

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.xenostar.zapfast.core.data.ChatRepository
import com.xenostar.zapfast.core.data.Conversation
import com.xenostar.zapfast.core.data.ConversationRepository
import com.xenostar.zapfast.core.data.Names
import com.xenostar.zapfast.core.data.ReceiptsRepository
import com.xenostar.zapfast.core.data.ZoneProvider
import com.xenostar.zapfast.core.model.ChatKind
import com.xenostar.zapfast.core.model.ChatMessage
import com.xenostar.zapfast.core.model.ContentKind
import com.xenostar.zapfast.core.model.MediaKind
import com.xenostar.zapfast.core.model.MessageContent
import com.xenostar.zapfast.core.model.MessageRef
import com.xenostar.zapfast.core.model.ReceiptKind
import com.xenostar.zapfast.core.model.markup.MarkupMention
import com.xenostar.zapfast.core.model.markup.parseMarkup
import com.xenostar.zapfast.feature.conversation.ConvItem
import com.xenostar.zapfast.feature.conversation.R
import com.xenostar.zapfast.feature.conversation.items
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.scan
import kotlinx.coroutines.flow.stateIn

/** Someone in a section, by name; [timeMs] is null for one still waiting. */
data class InfoPerson(val id: String, val name: String, val timeMs: Long?) {
    override fun toString(): String = "InfoPerson"
}

data class InfoSection(val kind: ReceiptKind, val people: List<InfoPerson>)

/** What is known of the message's receipts. */
sealed interface InfoReceipts {
    /** In a group: a section for each state; null until the core answers. */
    data class Group(val sections: List<InfoSection>?) : InfoReceipts

    /** With one person: when it was read and delivered, null while not known. */
    data class Direct(val readMs: Long?, val deliveredMs: Long?) : InfoReceipts
}

/** The message as its bubble, and its receipts. [closed]: the message is gone, and the screen goes with it. */
data class InfoUiState(
    val chatId: String = "",
    val bubble: ConvItem.Bubble? = null,
    val receipts: InfoReceipts? = null,
    val closed: Boolean = false
) {
    override fun toString(): String = "InfoUiState(receipts=$receipts, closed=$closed)"
}

/** Message info (spec 022): one of the owner's messages, read from the chat's window, and who got it. */
@HiltViewModel(assistedFactory = MessageInfoViewModel.Factory::class)
class MessageInfoViewModel
@Suppress("LongParameterList")
@AssistedInject
constructor(
    @Assisted private val ref: MessageRef,
    conversations: ConversationRepository,
    chats: ChatRepository,
    receipts: ReceiptsRepository,
    private val zones: ZoneProvider,
    @ApplicationContext context: Context
) : ViewModel() {
    @AssistedFactory
    interface Factory {
        fun create(ref: MessageRef): MessageInfoViewModel
    }

    private val you = context.getString(R.string.conv_you)
    private val unknown = context.getString(R.string.conv_unknown)
    private val group = chats.chats.value?.firstOrNull { it.id == ref.chat }?.kind == ChatKind.Group

    /** The last copy seen, and whether the message is gone: a window can also let go of one that is still there. */
    private data class Seen(val message: ChatMessage? = null, val gone: Boolean = false)

    /** Kept for as long as the screen is open, in the background too: what was seen is not in the window again. */
    private val seen: Flow<Seen> = conversations.conversation(ref.chat).scan(Seen()) { before, window ->
        val now = window.messages.firstOrNull { it.id == ref.id }
        when {
            now?.content is MessageContent.Deleted -> before.copy(gone = true)
            now != null -> Seen(now)
            before.message != null && window.covers(before.message) -> before.copy(gone = true)
            else -> before
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, Seen())

    /** Whether the window reaches over the message's time, so that it would be there. */
    private fun Conversation.covers(message: ChatMessage): Boolean {
        val oldest = messages.firstOrNull()?.timeMs ?: return loaded
        val newest = messages.last().timeMs
        return (archiveComplete || message.timeMs > oldest) && (!newestTrimmed || message.timeMs < newest)
    }

    val state: StateFlow<InfoUiState> =
        combine(
            seen,
            if (group) receipts.receipts(ref) else flowOf(null),
            conversations.contacts,
            conversations.ownIds
        ) { seen, answer, contacts, own ->
            val names = Names(contacts, own, you, unknown)
            val message = seen.message
            InfoUiState(
                chatId = ref.chat.value,
                bubble = message?.let { bubble(it, names) },
                receipts = when {
                    message == null -> null

                    group -> InfoReceipts.Group(
                        answer?.sections(message.playable) { names.display(it) }?.map { section ->
                            InfoSection(
                                section.kind,
                                section.rows.map { InfoPerson(it.id, names.display(it.id), it.timeMs) }
                            )
                        }
                    )

                    else -> InfoReceipts.Direct(message.readMs, message.deliveredMs)
                },
                closed = seen.gone
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), InfoUiState(ref.chat.value))

    /** Only a voice or video note is played. */
    private val ChatMessage.playable: Boolean
        get() = when (val content = content) {
            is MessageContent.Media -> content.kind == MediaKind.Voice
            is MessageContent.Labelled -> content.kind == ContentKind.VideoMessage
            else -> false
        }

    /** The message alone, as the conversation draws it. */
    private fun bubble(message: ChatMessage, names: Names): ConvItem.Bubble? {
        val mentions = message.mentions.map { MarkupMention(it.user, names.mention(it)) }
        return items(
            conversation = Conversation(messages = listOf(message), loaded = true),
            dividerId = null,
            unreadCount = 0,
            group = false,
            typist = null,
            names = names,
            zone = zones.zone(),
            spans = {
                when (val content = it.content) {
                    is MessageContent.Text -> parseMarkup(content.text, mentions)
                    is MessageContent.Interactive -> parseMarkup(content.text, mentions)
                    else -> emptyList()
                }
            },
            captionSpans = { _, caption -> parseMarkup(caption, mentions) }
        ).filterIsInstance<ConvItem.Bubble>().firstOrNull()
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
