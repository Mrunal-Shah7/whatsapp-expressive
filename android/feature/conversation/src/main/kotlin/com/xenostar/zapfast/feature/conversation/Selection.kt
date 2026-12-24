package com.xenostar.zapfast.feature.conversation

import com.xenostar.zapfast.core.data.words
import com.xenostar.zapfast.core.model.markup.Span
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** What can be done with a selection (spec 022, the button table; part 1's). */
enum class SelectionAction { Reply, Copy, Star, Unstar, Edit, Delete, SelectText }

/** The quick reactions over the one selected message: its [id], its side, and the owner's [current] reaction. */
data class QuickBar(val id: String, val outgoing: Boolean, val current: String?) {
    override fun toString(): String = "QuickBar(reacted=${current != null})"
}

/** The selection as the screen shows it. Only what fits every selected message is in [actions]. */
data class SelectionUi(
    val ids: Set<String>,
    val actions: Set<SelectionAction>,
    val quickBar: QuickBar?,
    val connected: Boolean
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
}

/** What the screen does once for a selection. */
sealed interface SelectionEffect {
    /** Copied: felt, and nothing said when Android says it. */
    data object Copied : SelectionEffect

    /** "Copied", or how many. */
    data class CopiedNotice(val count: Int) : SelectionEffect

    /** Something did not work: [words] is the string to show. */
    data class Failed(val words: Int) : SelectionEffect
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
            Panel.SelectText, Panel.Delete -> open.takeIf { ids.isNotEmpty() }
            null -> null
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

/**
 * The buttons for [selected] (spec 022, the button table): null when nothing is selected. [canEdit] is the composer's
 * rule.
 */
// One condition for each button of the table.
@Suppress("CyclomaticComplexMethod")
fun selectionUi(
    selected: List<ConvItem.Bubble>,
    writable: Boolean,
    connected: Boolean,
    canEdit: (ConvItem.Bubble) -> Boolean
): SelectionUi? {
    if (selected.isEmpty()) return null
    val one = selected.singleOrNull()
    val settled = selected.all { it.message.settled }
    val words = one?.message?.words() != null
    val actions = buildSet {
        if (one != null && settled && writable) add(SelectionAction.Reply)
        if (one == null || words) add(SelectionAction.Copy)
        if (settled) add(if (selected.all { it.starred }) SelectionAction.Unstar else SelectionAction.Star)
        if (one != null && canEdit(one)) add(SelectionAction.Edit)
        if (selected.all { it.message.settled || it.shownFailed }) add(SelectionAction.Delete)
        if (words) add(SelectionAction.SelectText)
    }
    val quickBar = one?.takeIf { settled && writable }?.message?.let { message ->
        QuickBar(message.id, message.fromMe, message.reactions.firstOrNull { it.fromMe }?.emoji)
    }
    return SelectionUi(selected.mapTo(LinkedHashSet()) { it.message.id }, actions, quickBar, connected)
}
