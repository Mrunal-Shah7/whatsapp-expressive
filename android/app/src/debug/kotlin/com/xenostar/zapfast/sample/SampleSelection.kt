package com.xenostar.zapfast.sample

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.xenostar.zapfast.core.data.Jump
import com.xenostar.zapfast.core.data.JumpState
import com.xenostar.zapfast.core.model.ChatMessage
import com.xenostar.zapfast.core.model.MessageRef
import com.xenostar.zapfast.core.model.Reaction
import com.xenostar.zapfast.core.samples.SampleConversations
import com.xenostar.zapfast.feature.conversation.ConvItem
import com.xenostar.zapfast.feature.conversation.ConversationUiState
import com.xenostar.zapfast.feature.conversation.Marks
import com.xenostar.zapfast.feature.conversation.Panel
import com.xenostar.zapfast.feature.conversation.PanelUi
import com.xenostar.zapfast.feature.conversation.Reactor
import com.xenostar.zapfast.feature.conversation.Selected
import com.xenostar.zapfast.feature.conversation.SelectionAction
import com.xenostar.zapfast.feature.conversation.SelectionCallbacks
import com.xenostar.zapfast.feature.conversation.SelectionController
import com.xenostar.zapfast.feature.conversation.selectionUi

/**
 * Selecting in a made-up chat (change 022). The rules are the real screen's; what is done to a message happens at once
 * and only here. Copying puts nothing on the phone's clipboard.
 */
// Its functions are what can be done with a selection, one each.
@Suppress("TooManyFunctions")
internal class SampleSelection(
    private val messages: () -> List<ChatMessage>,
    private val change: (List<ChatMessage>) -> Unit,
    private val reply: (ChatMessage) -> Unit,
    private val edit: (ChatMessage) -> Unit
) {
    val controller = SelectionController()
    var marks by mutableStateOf(Marks())
        private set
    private var jump by mutableStateOf<Jump?>(null)

    val callbacks = SelectionCallbacks(
        onToggle = ::toggle,
        onClose = controller::clear,
        onAction = ::act,
        onReact = ::react,
        onClosePanel = controller::closePanel,
        onRemoveReaction = ::removeReaction,
        onDeleteForMe = ::delete,
        onDeleteForEveryone = ::delete
    )

    fun toggle(id: String): Boolean = controller.toggle(id, messages().mapTo(HashSet()) { it.id })

    fun ask(message: ChatMessage) {
        controller.clear()
        toggle(message.id)
        controller.open(Panel.Delete)
    }

    fun whoReacted(message: ChatMessage) = controller.open(Panel.Reactions(message.id))

    fun goToQuote(message: ChatMessage) {
        val quoted = message.quote?.id?.takeIf { id -> messages().any { it.id == id } } ?: return
        jump = Jump(MessageRef(message.chat, quoted), JumpState.Ready)
    }

    fun jumped() {
        jump = null
    }

    /** [state] with what is selected and open. */
    fun on(state: ConversationUiState, now: Selected): ConversationUiState {
        val chosen = state.items.filterIsInstance<ConvItem.Bubble>().filter { it.message.id in now.ids }
        return state.copy(
            jump = jump,
            selection = selectionUi(chosen, writable = true, connected = true) { it.editable },
            panel = now.panel?.let { panel(it, chosen) }
        )
    }

    private fun panel(open: Panel, chosen: List<ConvItem.Bubble>): PanelUi? = when (open) {
        is Panel.Reactions -> messages().firstOrNull { it.id == open.id }?.reactions?.ifEmpty { null }?.let { all ->
            PanelUi.Reactions(
                all.sortedByDescending {
                    it.fromMe
                }.map { Reactor(it.sender, nameOf(it), it.emoji, it.fromMe) }
            )
        }

        Panel.SelectText -> chosen.singleOrNull()?.let { one ->
            PanelUi.SelectText(one.spans.ifEmpty { one.captionSpans })
        }

        Panel.Delete -> PanelUi.Delete(
            chosen.size,
            everyone = chosen.all {
                it.message.fromMe
            }
        ).takeIf { chosen.isNotEmpty() }
    }

    private fun nameOf(reaction: Reaction): String = if (reaction.fromMe) "You" else sampleName(reaction.sender)

    private fun chosen(): List<ChatMessage> = messages().filter { it.id in controller.state.value.ids }

    private fun act(action: SelectionAction) {
        val chosen = chosen()
        when (action) {
            SelectionAction.SelectText -> return controller.open(Panel.SelectText)
            SelectionAction.Delete -> return controller.open(Panel.Delete)
            SelectionAction.Reply -> chosen.singleOrNull()?.let(reply)
            SelectionAction.Edit -> chosen.singleOrNull()?.let(edit)
            SelectionAction.Star -> marks = marks.copy(starred = marks.starred + chosen.map { it.id })
            SelectionAction.Unstar -> marks = marks.copy(starred = marks.starred - chosen.mapTo(HashSet()) { it.id })
            SelectionAction.Copy -> Unit
        }
        controller.clear()
    }

    private fun react(emoji: String) {
        val id = controller.state.value.ids.singleOrNull() ?: return
        setReaction(id) { own -> emoji.takeIf { it != own } }
        controller.clear()
    }

    private fun removeReaction() {
        val open = controller.state.value.panel as? Panel.Reactions ?: return
        setReaction(open.id) { null }
        controller.closePanel()
    }

    /** The owner's reaction to [id] becomes what [next] makes of the one there. */
    private fun setReaction(id: String, next: (String?) -> String?) = change(
        messages().map { message ->
            if (message.id != id) return@map message
            val (own, others) = message.reactions.partition { it.fromMe }
            val new = next(own.firstOrNull()?.emoji)?.let {
                Reaction(SampleConversations.OWN_ID, fromMe = true, emoji = it)
            }
            message.copy(reactions = others + listOfNotNull(new))
        }
    )

    private fun delete() {
        val gone = controller.state.value.ids
        controller.clear()
        change(messages().filterNot { it.id in gone })
    }
}
