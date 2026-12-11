package com.xenostar.zapfast.service

import com.xenostar.zapfast.core.data.ConnectionStatus

/** Shows and clears the failure notification (spec 006, "The failure notification"). */
interface FailureNotifier {
    fun showFailure()

    fun clearFailure()
}

/** The connection notification's title, plus the failure notification. */
interface ConnectionNotifier : FailureNotifier {
    fun showTitle(title: ConnectionStatus)
}
