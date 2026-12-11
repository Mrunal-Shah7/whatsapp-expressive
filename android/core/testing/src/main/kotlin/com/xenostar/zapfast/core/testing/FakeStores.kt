package com.xenostar.zapfast.core.testing

import com.xenostar.zapfast.core.data.AcknowledgmentStore
import com.xenostar.zapfast.core.data.ConnectionStarter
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

/** The acknowledgment in memory. */
class FakeAcknowledgmentStore(initial: Boolean = false) : AcknowledgmentStore {
    override val acknowledged = MutableStateFlow(initial)

    override suspend fun isAcknowledged(): Boolean = acknowledged.value

    override suspend fun acknowledge() {
        acknowledged.value = true
    }
}

/** Counts the screen's requests to start the connection service. */
class FakeConnectionStarter : ConnectionStarter {
    var starts = 0

    override fun startForScreen() {
        starts++
    }
}
