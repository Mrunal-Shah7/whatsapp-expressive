package com.xenostar.zapfast.core.model

import kotlin.time.Duration

/**
 * The QR the core shows while linking, with how long WhatsApp said it stays valid (change 007). The payload links an
 * account: [toString] never prints it (PRD F-SEC-8).
 */
class PairingQr(val payload: String, val lifetime: Duration?) {
    override fun equals(other: Any?): Boolean =
        other is PairingQr && other.payload == payload && other.lifetime == lifetime

    override fun hashCode(): Int = 31 * payload.hashCode() + lifetime.hashCode()

    override fun toString(): String = "PairingQr(<redacted>, lifetime=$lifetime)"
}

/** The 8-character pairing code, with how long WhatsApp said it stays valid. [toString] never prints the code. */
class PairingCode(val code: String, val lifetime: Duration?) {
    override fun equals(other: Any?): Boolean = other is PairingCode && other.code == code && other.lifetime == lifetime

    override fun hashCode(): Int = 31 * code.hashCode() + lifetime.hashCode()

    override fun toString(): String = "PairingCode(<redacted>, lifetime=$lifetime)"
}

/** WhatsApp asked for the pairing code to be replaced: automatically, or only when the owner asks again. */
enum class CodeRefresh { Automatic, ByHand }

/** The core's history sync: whether it runs, and its percentage once WhatsApp sent one (change 007). */
data class SyncState(val running: Boolean = false, val percent: Int? = null)
