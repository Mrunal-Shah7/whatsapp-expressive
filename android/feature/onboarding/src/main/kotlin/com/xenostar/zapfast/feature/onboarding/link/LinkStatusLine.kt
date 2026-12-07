package com.xenostar.zapfast.feature.onboarding.link

import androidx.annotation.StringRes
import com.xenostar.zapfast.core.model.CoreState
import com.xenostar.zapfast.core.model.LinkStatus
import com.xenostar.zapfast.feature.onboarding.R

/** What the status card draws beside the words. */
enum class Indicator { Loading, NoNetworkIcon, ErrorIcon, Done }

/** The live status (spec 007, F-ONB-6). `CantConnect` takes the reason, from [failureReason]. */
enum class LinkStatusLine(@param:StringRes val text: Int, val indicator: Indicator) {
    CantConnect(R.string.status_cant_connect, Indicator.ErrorIcon),
    Starting(R.string.status_starting, Indicator.Loading),
    Waiting(R.string.status_waiting, Indicator.Loading),
    Asking(R.string.status_asking, Indicator.Loading),
    Connecting(R.string.status_connecting, Indicator.Loading),
    NoNetwork(R.string.status_no_network, Indicator.NoNetworkIcon),
    Linked(R.string.status_linked, Indicator.Done)
}

/** The spec's table: the first row that applies. The network only explains a wait in row 4. */
fun linkStatusLine(state: CoreState, usable: Boolean, pending: Boolean): LinkStatusLine {
    val link = (state as? CoreState.Running)?.link
    return when {
        state is CoreState.Failed || link is LinkStatus.Failed -> LinkStatusLine.CantConnect
        link == null || link == LinkStatus.Starting -> LinkStatusLine.Starting
        requestOffered(state) -> if (pending) LinkStatusLine.Asking else LinkStatusLine.Waiting
        link == LinkStatus.Connected -> LinkStatusLine.Linked
        !usable -> LinkStatusLine.NoNetwork
        else -> LinkStatusLine.Connecting
    }
}

/** The reason of a failed state, for "Can't connect: <reason>"; null otherwise. */
fun failureReason(state: CoreState): String? = when (state) {
    is CoreState.Failed -> state.reason
    is CoreState.Running -> (state.link as? LinkStatus.Failed)?.reason
    else -> null
}

/** Whether the core is ready for a code request: `Unlinked` with a QR or a code shown (row 3). */
fun requestOffered(state: CoreState): Boolean {
    val link = (state as? CoreState.Running)?.link as? LinkStatus.Unlinked ?: return false
    return link.qr != null || link.code != null
}
