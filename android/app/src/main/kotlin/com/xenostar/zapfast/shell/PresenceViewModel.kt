package com.xenostar.zapfast.shell

import androidx.compose.runtime.Composable
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleStartEffect
import com.xenostar.zapfast.core.data.ChatRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

/** Passes on whether the main shell is on screen (spec 015, revision 3). */
@HiltViewModel
class PresenceViewModel
@Inject
constructor(private val chats: ChatRepository) : ViewModel() {
    fun shown(online: Boolean) = chats.setOnline(online)

    override fun onCleared() = chats.setOnline(false)
}

/**
 * Online while the main shell is started (on screen), offline once it stops: the core announces offline 10 seconds
 * later, so a quick switch to another app does not flap.
 */
@Composable
fun ShowOnline(viewModel: PresenceViewModel = hiltViewModel()) {
    LifecycleStartEffect(viewModel) {
        viewModel.shown(true)
        onStopOrDispose { viewModel.shown(false) }
    }
}
