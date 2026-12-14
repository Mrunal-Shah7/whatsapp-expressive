package com.xenostar.zapfast.core.data

import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Whether any of ZapFast's screens is started (change 019): "ZapFast opens again" in spec 019. */
interface AppForeground {
    val started: StateFlow<Boolean>
}

/** [AppForeground] from the process's lifecycle, which Android reports on the main thread. */
@Singleton
class ProcessAppForeground @Inject constructor() :
    AppForeground,
    DefaultLifecycleObserver {
    private val state = MutableStateFlow(false)
    override val started: StateFlow<Boolean> = state.asStateFlow()

    /** Called once on the main thread, by the application at start-up. */
    fun observe() {
        ProcessLifecycleOwner.get().lifecycle.addObserver(this)
    }

    override fun onStart(owner: LifecycleOwner) {
        state.value = true
    }

    override fun onStop(owner: LifecycleOwner) {
        state.value = false
    }
}
