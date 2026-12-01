package com.xenostar.zapfast.link

import androidx.annotation.StringRes
import com.xenostar.zapfast.R
import com.xenostar.zapfast.core.model.CoreState
import com.xenostar.zapfast.core.model.LinkStatus

/** One status line: a string resource and, for some, a reason to fill in. */
data class StatusLine(@param:StringRes val text: Int, val arg: String? = null)

/** The status line for the core's state (spec 004, "The status screen"). */
fun statusLine(state: CoreState): StatusLine = when (state) {
    CoreState.Stopped -> StatusLine(R.string.status_not_started)

    CoreState.Starting -> StatusLine(R.string.status_starting)

    is CoreState.Failed -> StatusLine(R.string.status_failed, state.reason)

    is CoreState.Running ->
        when (val link = state.link) {
            LinkStatus.Starting -> StatusLine(R.string.status_starting)
            is LinkStatus.Unlinked -> StatusLine(R.string.status_not_linked)
            LinkStatus.Connecting -> StatusLine(R.string.status_connecting)
            LinkStatus.Connected -> StatusLine(R.string.status_connected)
            is LinkStatus.Disconnected -> StatusLine(R.string.status_disconnected, link.reason)
            LinkStatus.LoggedOut -> StatusLine(R.string.status_logged_out)
            is LinkStatus.Failed -> StatusLine(R.string.status_failed, link.reason)
        }
}

/** The number field keeps digits only, at most 15. */
fun phoneDigits(input: String): String = input.filter(Char::isDigit).take(MAX_DIGITS)

/** A request needs 8 to 15 digits and no request pending. */
fun canRequest(digits: String, pending: Boolean): Boolean = digits.length in MIN_DIGITS..MAX_DIGITS && !pending

private const val MIN_DIGITS = 8
private const val MAX_DIGITS = 15
