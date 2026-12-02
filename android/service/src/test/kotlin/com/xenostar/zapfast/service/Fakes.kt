package com.xenostar.zapfast.service

import com.xenostar.zapfast.core.data.LinkedStore
import kotlinx.coroutines.flow.MutableStateFlow

/** The linked flag in memory. */
class FakeLinkedStore(initial: Boolean = false) : LinkedStore {
    override val linked = MutableStateFlow(initial)

    override suspend fun isLinked(): Boolean = linked.value

    override suspend fun setLinked(linked: Boolean) {
        this.linked.value = linked
    }
}

/** Records titles and the failure notification. */
class FakeNotifier : ConnectionNotifier {
    val titles = mutableListOf<ConnectionTitle>()
    var failureShows = 0
    var failureClears = 0
    var failureVisible = false

    override fun showTitle(title: ConnectionTitle) {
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
