package com.xenostar.zapfast.sample

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.xenostar.zapfast.core.data.Jump
import com.xenostar.zapfast.core.data.JumpState
import com.xenostar.zapfast.core.model.ChatMessage
import com.xenostar.zapfast.core.model.MediaKind
import com.xenostar.zapfast.core.model.MessageContent
import com.xenostar.zapfast.core.model.MessageRef
import com.xenostar.zapfast.core.model.Pin
import com.xenostar.zapfast.core.model.PinFor
import com.xenostar.zapfast.core.model.Reaction
import com.xenostar.zapfast.core.samples.SampleChats
import com.xenostar.zapfast.core.samples.SampleConversations
import com.xenostar.zapfast.feature.conversation.BannerUi
import com.xenostar.zapfast.feature.conversation.ChatRules
import com.xenostar.zapfast.feature.conversation.ConvItem
import com.xenostar.zapfast.feature.conversation.ConversationUiState
import com.xenostar.zapfast.feature.conversation.Marks
import com.xenostar.zapfast.feature.conversation.Panel
import com.xenostar.zapfast.feature.conversation.PanelUi
import com.xenostar.zapfast.feature.conversation.PinUi
import com.xenostar.zapfast.feature.conversation.Reactor
import com.xenostar.zapfast.feature.conversation.Selected
import com.xenostar.zapfast.feature.conversation.SelectionAction
import com.xenostar.zapfast.feature.conversation.SelectionCallbacks
import com.xenostar.zapfast.feature.conversation.SelectionController
import com.xenostar.zapfast.feature.conversation.selectionUi

private const val SAMPLE_DAY_MS = 86_400_000L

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

    /** The pinned message the banner shows, counted from the newest. */
    private var shown by mutableIntStateOf(0)

    /** What was chosen to forward, for the page to show the picker. */
    var forwarding by mutableStateOf<List<String>?>(null)
    var info by mutableStateOf<ChatMessage?>(null)

    val callbacks = SelectionCallbacks(
        onToggle = ::toggle,
        onClose = controller::clear,
        onAction = ::act,
        onReact = ::react,
        onClosePanel = controller::closePanel,
        onRemoveReaction = ::removeReaction,
        onDeleteForMe = ::delete,
        onDeleteForEveryone = ::delete,
        onBanner = ::banner,
        onPins = { controller.open(Panel.Pins) },
        onPickPin = ::goToPin,
        onPin = ::pin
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

    private fun pin(lasts: PinFor) {
        val message = chosen().singleOrNull() ?: return
        val now = SampleChats.NOW.toEpochMilli()
        val until = now + (lasts.ordinal + 1) * SAMPLE_DAY_MS
        val pin = Pin(message.id, now, until, words(message), emptyList(), byMe = true, by = null)
        marks = marks.copy(pins = listOf(pin) + marks.pins)
        shown = 0
        controller.clear()
    }

    private fun banner() {
        val pins = marks.pins.ifEmpty { return }
        val at = shown.coerceAtMost(pins.lastIndex)
        shown = (at + 1) % pins.size
        goTo(pins[at].id)
    }

    private fun goToPin(id: String) {
        controller.closePanel()
        shown = marks.pins.indexOfFirst { it.id == id }.coerceAtLeast(0)
        goTo(id)
    }

    private fun goTo(id: String) {
        val message = messages().firstOrNull { it.id == id } ?: return
        jump = Jump(MessageRef(message.chat, id), JumpState.Ready)
    }

    private fun words(message: ChatMessage): String = when (val content = message.content) {
        is MessageContent.Text -> content.text
        is MessageContent.Labelled -> content.label
        is MessageContent.Media -> if (content.kind == MediaKind.Voice) "Voice message" else "Photo"
        else -> ""
    }

    /** [state] with what is selected and open. */
    fun on(state: ConversationUiState, now: Selected): ConversationUiState {
        val chosen = state.items.filterIsInstance<ConvItem.Bubble>().filter { it.message.id in now.ids }
        return state.copy(
            jump = jump,
            banner = marks.pins.takeIf { it.isNotEmpty() }?.let { pins ->
                val at = shown.coerceAtMost(pins.lastIndex)
                BannerUi(pins[at].id, pins[at].text, at + 1, pins.size)
            },
            selection = selectionUi(chosen, ChatRules(true, pinned = marks.pins.mapTo(HashSet()) { it.id }), true) {
                it.editable
            },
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

        Panel.PinTime -> PanelUi.PinTime.takeIf { chosen.isNotEmpty() }

        Panel.Pins -> PanelUi.Pins(marks.pins.map { PinUi(it.id, it.text, true, null, it.pinnedAtMs) })
            .takeIf { it.rows.isNotEmpty() }
    }

    private fun nameOf(reaction: Reaction): String = if (reaction.fromMe) "You" else sampleName(reaction.sender)

    private fun chosen(): List<ChatMessage> = messages().filter { it.id in controller.state.value.ids }

    /** What opens over the chat keeps the selection; anything else ends it. */
    private fun act(action: SelectionAction) {
        val panel = when (action) {
            SelectionAction.SelectText -> Panel.SelectText
            SelectionAction.Delete -> Panel.Delete
            SelectionAction.Pin -> Panel.PinTime
            else -> null
        }
        if (panel != null) {
            controller.open(panel)
        } else {
            carryOut(action, chosen())
            controller.clear()
        }
    }

    private fun carryOut(action: SelectionAction, chosen: List<ChatMessage>) {
        val ids = chosen.mapTo(HashSet()) { it.id }
        when (action) {
            SelectionAction.Reply -> chosen.singleOrNull()?.let(reply)
            SelectionAction.Edit -> chosen.singleOrNull()?.let(edit)
            SelectionAction.Star -> marks = marks.copy(starred = marks.starred + ids)
            SelectionAction.Unstar -> marks = marks.copy(starred = marks.starred - ids)
            SelectionAction.Forward -> forwarding = chosen.map { it.id }
            SelectionAction.Unpin -> marks = marks.copy(pins = marks.pins.filterNot { it.id in ids })
            SelectionAction.Info -> info = chosen.singleOrNull()
            else -> Unit
        }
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
