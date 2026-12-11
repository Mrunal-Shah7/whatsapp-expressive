package com.xenostar.zapfast.core.testing

import com.xenostar.zapfast.core.data.LinkRepository
import com.xenostar.zapfast.core.model.CoreState
import com.xenostar.zapfast.core.model.SyncState
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow

/** A scripted link repository for screen tests (change 007); `requested` records each code request's digits. */
class FakeLinkRepository : LinkRepository {
    override val state = MutableStateFlow<CoreState>(CoreState.Stopped)
    override val errors = MutableSharedFlow<String>(extraBufferCapacity = 8)
    override val sync = MutableStateFlow(SyncState())
    override val ownNumber = MutableStateFlow<String?>(null)
    override val usableNetwork = MutableStateFlow(true)
    val requested = mutableListOf<String>()

    override fun requestPairingCode(digits: String) {
        requested += digits
    }
}
