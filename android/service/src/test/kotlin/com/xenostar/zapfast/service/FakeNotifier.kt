package com.xenostar.zapfast.service

import com.xenostar.zapfast.core.data.ConnectionStatus
/** Records titles and the failure notification. */
class FakeNotifier : ConnectionNotifier {
    val titles = mutableListOf<ConnectionStatus>()
    var failureShows = 0
    var failureClears = 0
    var failureVisible = false

    override fun showTitle(title: ConnectionStatus) {
        titles += title
    }

    override fun showFailure() {
        failureShows++
        failureVisible = true
    }

    override fun clearFailure() {
        failureClears++
        failureVisible = false
    }
}
