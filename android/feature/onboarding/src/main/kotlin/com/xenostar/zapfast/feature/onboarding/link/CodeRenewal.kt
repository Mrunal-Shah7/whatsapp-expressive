package com.xenostar.zapfast.feature.onboarding.link

import com.xenostar.zapfast.core.model.CodeRefresh

/**
 * The pairing code's renewal (spec 007, question 1; plan 007's table). Up to [MAX_AUTOMATIC] new codes for the same
 * number by itself after each request the owner makes; then "Code expired". Each method returns whether to send a
 * request now.
 */
class CodeRenewal {
    var autoCount = 0
        private set
    var expired = false
        private set
    var due = false
        private set

    /** The owner asked for a code. */
    fun ownRequest(): Boolean {
        reset()
        return true
    }

    /** The owner changed the number or the country. */
    fun numberChanged() = reset()

    /** A new code is on screen. */
    fun codeShown() {
        expired = false
        due = false
    }

    /** The code's countdown reached 0; [ready] when the core takes a request now. */
    fun countdownEnded(ready: Boolean): Boolean = automatic(ready)

    /** WhatsApp asked for the code to be replaced. */
    fun refresh(kind: CodeRefresh, ready: Boolean): Boolean = when (kind) {
        CodeRefresh.Automatic -> automatic(ready)

        CodeRefresh.ByHand -> {
            expired = true
            due = false
            false
        }
    }

    /** The core became ready for a request: a renewal that waited goes out. */
    fun becameReady(): Boolean {
        if (!due) return false
        due = false
        autoCount++
        return true
    }

    /** A request failed: a renewal that waited for it is not sent. */
    fun cancelDue() {
        due = false
    }

    /** The core dropped the code (the session ended): the card goes; a new request is the owner's. */
    fun codeDropped() {
        due = false
        expired = false
    }

    private fun automatic(ready: Boolean): Boolean = when {
        autoCount >= MAX_AUTOMATIC -> {
            expired = true
            false
        }

        !ready -> {
            due = true
            false
        }

        else -> {
            autoCount++
            true
        }
    }

    private fun reset() {
        autoCount = 0
        expired = false
        due = false
    }

    companion object {
        const val MAX_AUTOMATIC = 3
    }
}
