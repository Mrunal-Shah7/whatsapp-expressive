package com.xenostar.zapfast.core.model

/** One person's receipts for an own group message (change 022). [expected]: the message was sent to them. */
data class Recipient(
    val id: String,
    val expected: Boolean,
    val deliveredMs: Long?,
    val readMs: Long?,
    val playedMs: Long?
) {
    override fun toString(): String =
        "Recipient(expected=$expected, delivered=${deliveredMs != null}, read=${readMs != null}, " +
            "played=${playedMs != null})"
}

enum class ReceiptKind { Played, Read, Delivered, Waiting }

/** One person in a section; [timeMs] is null for one still waiting. */
data class ReceiptRow(val id: String, val timeMs: Long?) {
    override fun toString(): String = "ReceiptRow"
}

data class ReceiptSection(val kind: ReceiptKind, val rows: List<ReceiptRow>)

data class MessageReceipts(val ref: MessageRef, val recipients: List<Recipient>) {
    override fun toString(): String = "MessageReceipts(count=${recipients.size})"

    /**
     * The sections of message info, each person in one and none empty, as the core's type of the same name sorts them:
     * the newest first, and the waiting ones by [name]. Only a voice or video note is [playable]; of any other message
     * a played receipt counts as read.
     */
    fun sections(playable: Boolean, name: (String) -> String): List<ReceiptSection> {
        val played = recipients.filter { playable && it.playedMs != null }
        val read = (recipients - played.toSet()).filter { it.readMs != null || it.playedMs != null }
        val rest = recipients - played.toSet() - read.toSet()
        val delivered = rest.filter { it.deliveredMs != null }
        val waiting = rest.filter { it.expected && it.deliveredMs == null }
        return listOf(
            ReceiptSection(ReceiptKind.Played, played.newestFirst { it.playedMs }),
            ReceiptSection(ReceiptKind.Read, read.newestFirst { it.readMs ?: it.playedMs }),
            ReceiptSection(ReceiptKind.Delivered, delivered.newestFirst { it.deliveredMs }),
            ReceiptSection(ReceiptKind.Waiting, waiting.sortedBy { name(it.id) }.map { ReceiptRow(it.id, null) })
        ).filter { it.rows.isNotEmpty() }
    }

    private fun List<Recipient>.newestFirst(time: (Recipient) -> Long?): List<ReceiptRow> =
        map { ReceiptRow(it.id, time(it)) }.sortedWith(compareByDescending<ReceiptRow> { it.timeMs }.thenBy { it.id })
}
