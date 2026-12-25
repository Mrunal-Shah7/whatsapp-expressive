package com.xenostar.zapfast.feature.conversation

import com.xenostar.zapfast.core.data.Names
import com.xenostar.zapfast.core.model.Pin
import com.xenostar.zapfast.core.model.markup.MarkupMention
import com.xenostar.zapfast.core.model.markup.plainMarkup
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** At most this many messages are pinned in a chat, as on WhatsApp. */
internal const val MOST_PINS = 3

private val Blank = Regex("""\s+""")

/** Which of a chat's pins the banner shows (spec 022, "The banner"): the newest first, then the next at each tap. */
internal class PinsController {
    private val mutableShown = MutableStateFlow<String?>(null)

    /** The pin to show, by message; null, or one that is gone, stands for the newest. */
    val shown: StateFlow<String?> = mutableShown.asStateFlow()

    /** The banner was tapped: gives the message to go to, and shows the next one. */
    fun step(pins: List<Pin>): String? {
        if (pins.isEmpty()) return null
        val index = pins.at(mutableShown.value)
        // Back at the newest it stays there, so that one pinned after it shows at once.
        mutableShown.value = pins.getOrNull(index + 1)?.id
        return pins[index].id
    }

    /** One was picked from the list. */
    fun show(id: String) {
        mutableShown.value = id
    }
}

private fun List<Pin>.at(shown: String?): Int = indexOfFirst { it.id == shown }.coerceAtLeast(0)

internal fun banner(pins: List<Pin>, shown: String?, names: Names): BannerUi? {
    if (pins.isEmpty()) return null
    val index = pins.at(shown)
    return BannerUi(pins[index].id, pinWords(pins[index], names), index + 1, pins.size)
}

internal fun pinRows(pins: List<Pin>, names: Names): List<PinUi> =
    pins.map { PinUi(it.id, pinWords(it, names), it.byMe, it.by?.let(names::display), it.pinnedAtMs) }

/** A pinned message's words on one line: without marks, and with the people it mentions by name. */
private fun pinWords(pin: Pin, names: Names): String =
    plainMarkup(pin.text, pin.mentions.map { MarkupMention(it.user, names.mention(it)) }).replace(Blank, " ").trim()
