package com.xenostar.zapfast.core.data

import com.xenostar.zapfast.core.model.CoreState
import com.xenostar.zapfast.core.model.LinkStatus

/** Stopped, failed, unlinked or logged out; a connection that only dropped keeps everything (change 022). */
internal fun CoreState.accountGone(): Boolean = when (this) {
    CoreState.Stopped, is CoreState.Failed -> true
    CoreState.Starting -> false
    is CoreState.Running -> link is LinkStatus.Unlinked || link == LinkStatus.LoggedOut
}
