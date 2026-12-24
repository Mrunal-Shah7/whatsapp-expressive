package com.xenostar.zapfast.feature.conversation

import com.xenostar.zapfast.core.data.Names
import com.xenostar.zapfast.core.model.Reaction

/** The desktop's six, in its order (spec 022, "The quick bar"). */
internal val QuickReactions = listOf("👍", "❤️", "😂", "😮", "😢", "🙏")

/** One emoji can come with or without the mark that asks for its coloured form. */
private const val COLOURED = "\uFE0F"

/** Whether two emoji are the same reaction. */
internal fun sameEmoji(a: String, b: String): Boolean = a.replace(COLOURED, "") == b.replace(COLOURED, "")

/** The quick bar's emoji, with the owner's [current] one at the end when it is another. */
internal fun quickReactions(current: String?): List<String> =
    if (current == null || QuickReactions.any { sameEmoji(it, current) }) QuickReactions else QuickReactions + current

/** Every reaction with one form of its emoji: the first met. */
internal fun List<Reaction>.inOneForm(): List<Reaction> {
    val forms = mutableMapOf<String, String>()
    return map { it.copy(emoji = forms.getOrPut(it.emoji.replace(COLOURED, "")) { it.emoji }) }
}

/** Who reacted with what, for the sheet; [id] draws the avatar. */
data class Reactor(val id: String, val name: String, val emoji: String, val own: Boolean) {
    override fun toString(): String = "Reactor(own=$own)"
}

/** The owner first, then the others by name (spec 022, "React"). */
internal fun reactors(reactions: List<Reaction>, names: Names): List<Reactor> = reactions.inOneForm()
    .map { Reactor(it.sender, names.display(it.sender), it.emoji, it.fromMe) }
    .sortedWith(compareByDescending<Reactor> { it.own }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.name })
