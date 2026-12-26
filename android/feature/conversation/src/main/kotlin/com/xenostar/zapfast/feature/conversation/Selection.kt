package com.xenostar.zapfast.feature.conversation

import android.content.res.Resources
import com.xenostar.zapfast.core.data.words
import com.xenostar.zapfast.core.model.ForwardRequest
import com.xenostar.zapfast.core.model.MessageRef
import com.xenostar.zapfast.core.model.Receipt
import com.xenostar.zapfast.core.model.markup.Span
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** What can be done with a selection (spec 022, the button table), in the toolbar's order. */
enum class SelectionAction {
    Reply,
    Forward,
    Copy,
    Star,
    Unstar,
    Pin,
    Unpin,
    Info,
    Edit,
    Delete,
    Save,
    Share,
    SelectText
}

/** The quick reactions over the one selected message: its [id], its side, and the owner's [current] reaction. */
data class QuickBar(val id: String, val outgoing: Boolean, val current: String?) {
    override fun toString(): String = "QuickBar(reacted=${current != null})"
}

/** The selection as the screen shows it. Only what fits every selected message is in [actions]. */
data class SelectionUi(
    val ids: Set<String>,
    val actions: Set<SelectionAction>,
    val quickBar: QuickBar?,
    val connected: Boolean,
    /** Delete works now: connected, or every selected message failed, which concerns this phone alone. */
    val deletes: Boolean = connected
) {
    override fun toString(): String = "SelectionUi(count=${ids.size}, actions=$actions, connected=$connected)"
}

/** What is open over the conversation. */
sealed interface PanelUi {
    /** Who reacted, the owner first. */
    data class Reactions(val rows: List<Reactor>) : PanelUi {
        override fun toString(): String = "Reactions(count=${rows.size})"
    }

    data class SelectText(val spans: List<Span>) : PanelUi {
        override fun toString(): String = "SelectText"
    }

    /** "Delete [count] messages?", [everyone] when they can be deleted for everyone. */
    data class Delete(val count: Int, val everyone: Boolean) : PanelUi

    /** "Choose how long your pin lasts". */
    data object PinTime : PanelUi

    /** Every pinned message, newest first. */
    data class Pins(val rows: List<PinUi>) : PanelUi {
        override fun toString(): String = "Pins(count=${rows.size})"
    }
}

/** A pinned message in the list of them all: [by] is null when it is not known who pinned it. */
data class PinUi(val id: String, val text: String, val own: Boolean, val by: String?, val pinnedAtMs: Long) {
    override fun toString(): String = "PinUi(own=$own)"
}

/** What the screen does once for a selection. */
sealed interface SelectionEffect {
    /** Copied: felt, and nothing said when Android says it. */
    data object Copied : SelectionEffect

    /** Something is said. */
    sealed interface Notice : SelectionEffect {
        /** Of something that did not work. */
        val unwelcome: Boolean get() = true

        fun text(resources: Resources): String
    }

    /** "Copied", or how many. */
    data class CopiedNotice(val count: Int) : Notice {
        override val unwelcome = false

        override fun text(resources: Resources): String = if (count == 1) {
            resources.getString(R.string.conv_copied)
        } else {
            resources.getQuantityString(R.plurals.conv_copied_many, count, count)
        }
    }

    /** Something did not work: [words] is the string to show. */
    data class Failed(val words: Int) : Notice {
        override fun text(resources: Resources): String = resources.getString(words)
    }

    /** A copy is in the phone's own [folder]. */
    data class Saved(val folder: String) : Notice {
        override val unwelcome = false

        override fun text(resources: Resources): String = resources.getString(R.string.media_saved, folder)
    }

    /** What a pick left out, one sentence for each reason (change 028). */
    data class LeftOut(val words: List<Int>) : Notice {
        override fun text(resources: Resources): String = words.joinToString(". ") { resources.getString(it) }
    }

    /** A forward is over; [failed] messages did not reach every chat. */
    data class Forwarded(val failed: Int) : Notice {
        override val unwelcome = failed > 0

        override fun text(resources: Resources): String = if (failed == 0) {
            resources.getString(R.string.conv_forwarded_all)
        } else {
            resources.getQuantityString(R.plurals.conv_forward_failed, failed, failed)
        }
    }

    data class OpenForward(val request: ForwardRequest) : SelectionEffect

    data class OpenInfo(val ref: MessageRef) : SelectionEffect
}

/** Which messages are selected and which panel is open, by id. It outlives a rotation, not the process. */
data class Selected(val ids: Set<String> = emptySet(), val panel: Panel? = null) {
    override fun toString(): String = "Selected(count=${ids.size}, panel=${panel != null})"
}

sealed interface Panel {
    data class Reactions(val id: String) : Panel {
        override fun toString(): String = "Reactions"
    }

    data object SelectText : Panel

    data object Delete : Panel

    data object PinTime : Panel

    /** It is about the chat, not the selection. */
    data object Pins : Panel
}

/** The rules for selecting (spec 022, "Selecting messages"). */
class SelectionController {
    private val mutableState = MutableStateFlow(Selected())
    val state: StateFlow<Selected> = mutableState.asStateFlow()

    /**
     * Adds [id], or takes it out when it is selected. [present] are the ids still there to be selected: the others are
     * forgotten. False when it would be one too many.
     */
    fun toggle(id: String, present: Set<String>): Boolean {
        val ids = mutableState.value.ids intersect present
        if (id !in ids && ids.size >= MOST) return false
        mutableState.value = Selected(if (id in ids) ids - id else ids + id)
        return true
    }

    /**
     * The chat's window changed: what is not among [present] any more is let go for good, so that it does not come back
     * selected; the sheet of who reacted closes with the last of the [reacted] messages' reactions.
     */
    fun keep(present: Set<String>, reacted: Set<String>) = mutableState.update { now ->
        val ids = now.ids intersect present
        val panel = when (val open = now.panel) {
            is Panel.Reactions -> open.takeIf { it.id in reacted }
            Panel.SelectText, Panel.Delete, Panel.PinTime -> open.takeIf { ids.isNotEmpty() }
            Panel.Pins, null -> open
        }
        Selected(ids, panel)
    }

    fun open(panel: Panel) = mutableState.update { it.copy(panel = panel) }

    /** Closes the panel; the selection stays. */
    fun closePanel() = mutableState.update { it.copy(panel = null) }

    fun clear() {
        mutableState.value = Selected()
    }

    companion object {
        /** At most this many at once (owner, spec 022 question 9). */
        const val MOST = 100
    }
}

/** What the chat allows, for the button table: writing, pinning in it, and the messages pinned now. */
data class ChatRules(val writable: Boolean, val mayPin: Boolean = true, val pinned: Set<String> = emptySet()) {
    /** A settled message can be pinned here, or unpinned. */
    fun pins(item: ConvItem.Bubble): Boolean = writable && mayPin && !item.message.content.viewOnce
}

/**
 * The buttons for [selected] (spec 022, the button table): null when nothing is selected. [canEdit] is the composer's
 * rule.
 */
// One condition for each button of the table.
@Suppress("CyclomaticComplexMethod")
fun selectionUi(
    selected: List<ConvItem.Bubble>,
    chat: ChatRules,
    connected: Boolean,
    /** Failed uploads among them (change 028): then all that is left to do is Delete. */
    uploads: List<ConvItem.Upload> = emptyList(),
    canEdit: (ConvItem.Bubble) -> Boolean
): SelectionUi? {
    if (uploads.isNotEmpty() || selected.isEmpty()) return withUploads(selected, uploads, connected)
    val one = selected.singleOrNull()
    val settled = selected.all { it.message.settled }
    val words = one?.message?.words() != null
    val actions = buildSet {
        if (one != null && settled && chat.writable) add(SelectionAction.Reply)
        if (settled && selected.all { it.message.content.forwardable }) add(SelectionAction.Forward)
        if (one == null || words) add(SelectionAction.Copy)
        if (settled) add(if (selected.all { it.starred }) SelectionAction.Unstar else SelectionAction.Star)
        if (one != null && settled && chat.pins(one)) {
            add(if (one.message.id in chat.pinned) SelectionAction.Unpin else SelectionAction.Pin)
        }
        if (one != null && settled && one.message.fromMe) add(SelectionAction.Info)
        if (one != null && canEdit(one)) add(SelectionAction.Edit)
        if (selected.all { it.message.settled || it.shownFailed }) add(SelectionAction.Delete)
        if (one?.message?.keepable == true) {
            add(SelectionAction.Save)
            add(SelectionAction.Share)
        }
        if (words) add(SelectionAction.SelectText)
    }
    val quickBar = one?.takeIf { settled && chat.writable }?.message?.let { message ->
        QuickBar(message.id, message.fromMe, message.reactions.firstOrNull { it.fromMe }?.emoji)
    }
    return SelectionUi(
        selected.mapTo(LinkedHashSet()) { it.message.id },
        actions,
        quickBar,
        connected,
        deletes = connected || selected.all { it.message.receipt == Receipt.Failed }
    )
}

private fun withUploads(
    selected: List<ConvItem.Bubble>,
    uploads: List<ConvItem.Upload>,
    connected: Boolean
): SelectionUi? = SelectionUi(
    (selected.map { it.message.id } + uploads.map { it.key }).toSet(),
    if (selected.all { it.message.settled || it.shownFailed }) setOf(SelectionAction.Delete) else emptySet(),
    quickBar = null,
    connected,
    deletes = connected || selected.all { it.message.receipt == Receipt.Failed }
).takeIf { it.ids.isNotEmpty() }
