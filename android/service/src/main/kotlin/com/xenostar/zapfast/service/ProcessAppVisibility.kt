package com.xenostar.zapfast.service

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ProcessLifecycleOwner
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/**
 * Whether ZapFast is in the foreground, from the process lifecycle. Created on the main thread (it is injected into
 * the service, whose `onCreate` runs there); it starts from the current state, so a first open reads `true` at once.
 */
@Singleton
class ProcessAppVisibility @Inject constructor() : AppVisibility {
    private val lifecycle = ProcessLifecycleOwner.get().lifecycle

    override val visible: StateFlow<Boolean> =
        lifecycle.currentStateFlow
            .map { it.isAtLeast(Lifecycle.State.STARTED) }
            .stateIn(MainScope(), SharingStarted.Eagerly, lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
}
