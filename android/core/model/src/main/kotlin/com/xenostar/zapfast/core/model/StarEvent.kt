package com.xenostar.zapfast.core.model

/** What the core says about stars (change 022). The text forms hide ids (PRD F-SEC-8). */
sealed interface StarEvent {
    val chat: ChatId

    /** Every starred message of a chat, sent each time its newest page is loaded. */
    data class Ids(override val chat: ChatId, val ids: Set<String>) : StarEvent {
        override fun toString(): String = "Ids(count=${ids.size})"
    }

    /** A star that changed: asked for here ([local]), or made on the phone or another device. */
    data class Changed(override val chat: ChatId, val id: String, val starred: Boolean, val local: Boolean) :
        StarEvent {
        override fun toString(): String = "Changed(starred=$starred, local=$local)"
    }
}
