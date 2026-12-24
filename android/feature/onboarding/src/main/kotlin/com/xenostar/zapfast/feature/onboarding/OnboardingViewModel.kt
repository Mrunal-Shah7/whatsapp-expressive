package com.xenostar.zapfast.feature.onboarding

import android.annotation.SuppressLint
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.xenostar.zapfast.core.data.AcknowledgmentStore
import com.xenostar.zapfast.core.data.LinkedStore
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/** A screen's request to move: push [key], or with [replace] make it the only entry. */
data class Navigate(val key: OnboardingKey, val replace: Boolean)

/**
 * The onboarding back stack (change 007), scoped to the activity. It is read from the two stored flags once, then
 * moved by the screens; when the link is lost while the main shell is on top, Link replaces it.
 */
// The back stack is a snapshot list inside a state, so changes to either recompose (lint's warning does not apply).
@SuppressLint("MutableCollectionMutableState")
@HiltViewModel
class OnboardingViewModel
@Inject
constructor(acknowledgment: AcknowledgmentStore, linked: LinkedStore) : ViewModel() {
    /** Null until the flags are read. */
    var backStack: SnapshotStateList<OnboardingKey>? by mutableStateOf(null)
        private set

    init {
        viewModelScope.launch {
            val stack = mutableStateListOf(startKey(acknowledgment.isAcknowledged(), linked.isLinked()))
            backStack = stack
            var wasLinked: Boolean? = null
            linked.linked.distinctUntilChanged().collect { now ->
                if (wasLinked == true && !now && stack.lastOrNull() == MainKey) {
                    stack.clear()
                    stack.add(LinkKey)
                }
                wasLinked = now
            }
        }
    }

    fun navigate(move: Navigate) {
        val stack = backStack ?: return
        // A second tap before the next screen is drawn asks for the same step once more.
        if (stack.lastOrNull() == move.key) return
        if (move.replace) stack.clear()
        stack.add(move.key)
    }

    /**
     * The back arrow of [key]'s screen: one step, once. It does nothing when that screen has been left already. False
     * when only one is left (Back then leaves the app).
     */
    fun backFrom(key: OnboardingKey): Boolean = backStack?.lastOrNull() != key || back()

    /** Android's Back. Pops the top entry; false when only one is left (Back then leaves the app). */
    fun back(): Boolean {
        val stack = backStack
        if (stack == null || stack.size <= 1) return false
        stack.removeAt(stack.lastIndex)
        return true
    }
}
