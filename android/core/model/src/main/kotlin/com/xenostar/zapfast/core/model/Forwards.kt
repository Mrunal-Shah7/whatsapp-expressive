package com.xenostar.zapfast.core.model

/** One message of a forward (change 022): the message asked for, and its [copy]'s id, null when it was not copied. */
data class ForwardCopy(val source: String, val copy: String?) {
    override fun toString(): String = "ForwardCopy(copied=${copy != null})"
}

/**
 * What the owner chose to forward: [ids] of the chat [from], oldest first. [labelled]: a copy will carry "Forwarded".
 */
data class ForwardRequest(val from: ChatId, val ids: List<String>, val labelled: Boolean) {
    override fun toString(): String = "ForwardRequest(count=${ids.size}, labelled=$labelled)"
}

/** How many chats the messages [ids] of [from] may go to: the core's answer. */
data class ForwardLimit(val from: ChatId, val ids: List<String>, val limit: Int) {
    override fun toString(): String = "ForwardLimit(limit=$limit)"
}
