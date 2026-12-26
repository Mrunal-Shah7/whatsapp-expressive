package com.xenostar.zapfast.core.data.upload

import com.xenostar.zapfast.core.bridge.ApplicationScope
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** The one HD switch (spec 028): a turn shows everywhere at once, and is stored whatever becomes of the screen. */
@Singleton
class HdSwitch
@Inject
constructor(
    private val store: SendQualityStore,
    @param:ApplicationScope private val scope: CoroutineScope
) {
    private val state = MutableStateFlow<Boolean?>(null)
    private val shown = MutableStateFlow(false)
    val hd: StateFlow<Boolean> = shown.asStateFlow()
    private val writing = Mutex()

    init {
        scope.launch {
            val stored = store.hd.first()
            // Not over a turn that came first.
            if (state.compareAndSet(null, stored)) shown.value = stored
        }
    }

    fun set(on: Boolean) {
        state.value = on
        shown.value = on
        // Each writes what is shown by then, so that the last turn is the one kept.
        scope.launch { writing.withLock { store.setHd(shown.value) } }
    }
}
