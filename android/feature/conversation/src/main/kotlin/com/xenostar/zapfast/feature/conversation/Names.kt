package com.xenostar.zapfast.feature.conversation

import android.telephony.PhoneNumberUtils
import com.xenostar.zapfast.core.model.Contact
import com.xenostar.zapfast.core.model.MentionRef

/**
 * How people are named in a conversation (spec 016, "Names"): the contact's name as the core knows it; else their
 * WhatsApp name with a tilde; else their phone number, formatted. A privacy id (`@lid`) has no number to show.
 */
class Names(
    private val contacts: Map<String, Contact>,
    private val ownIds: Set<String>,
    private val you: String,
    private val unknown: String,
    private val formatNumber: (String) -> String = ::formatPhone
) {
    fun isOwn(id: String): Boolean = id in ownIds

    /** A sender's, typist's or quoted person's name; [senderName] is the push name the message carries. */
    @Suppress("ReturnCount")
    fun display(id: String, senderName: String? = null): String {
        if (isOwn(id)) return you
        val contact = contacts[id]
        contact?.fullName.nonBlank()?.let { return it }
        contact?.pushName.nonBlank()?.let { return "~$it" }
        senderName.nonBlank()?.let { return "~$it" }
        return number(id) ?: unknown
    }

    /** A member's name in a group (its line, senders, typists): the first name where the contact has one. */
    fun member(id: String, senderName: String? = null): String {
        if (isOwn(id)) return you
        return contacts[id]?.firstName.nonBlank() ?: display(id, senderName)
    }

    /** The group's member line: names, comma-separated, with the owner last. */
    fun membersLine(members: List<String>): String {
        val others = members.filterNot(::isOwn).map(::member)
        val own = if (members.any(::isOwn)) listOf(you) else emptyList()
        return (others + own).joinToString(", ")
    }

    /** What a mention shows after its `@`: "all" for everyone, otherwise the person's name. */
    fun mention(ref: MentionRef): String = if (ref.id == MentionRef.ALL_ID) "all" else display(ref.id)

    private fun number(id: String): String? {
        val digits = id.substringBefore('@')
        if (!id.endsWith(PHONE_SUFFIX) || digits.isEmpty() || !digits.all { it in '0'..'9' }) return null
        return formatNumber(digits)
    }

    private fun String?.nonBlank(): String? = this?.takeIf { it.isNotBlank() }

    private companion object {
        const val PHONE_SUFFIX = "@s.whatsapp.net"
    }
}

/** The number in the international form the phone's own formatter gives, or the bare "+digits" without one. */
internal fun formatPhone(digits: String): String =
    PhoneNumberUtils.formatNumber("+$digits", DEFAULT_REGION) ?: "+$digits"

private const val DEFAULT_REGION = "IN"
