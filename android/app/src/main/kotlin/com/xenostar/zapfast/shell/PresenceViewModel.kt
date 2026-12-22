package com.xenostar.zapfast.shell

import androidx.compose.runtime.Composable
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.viewModelScope
import com.xenostar.zapfast.core.data.ChatRepository
import com.xenostar.zapfast.core.data.PictureInPicture
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

/**
 * Passes on whether the main shell is on screen (spec 015, revision 3); a video in the picture-in-picture window alone
 * does not count (spec 019).
 */
@HiltViewModel
class PresenceViewModel
@Inject
constructor(private val chats: ChatRepository, pictureInPicture: PictureInPicture) :
    ViewModel() {
    private val started = MutableStateFlow(false)

    init {
        viewModelScope.launch {
            combine(started, pictureInPicture.active) { on, pip -> on && !pip }
                .distinctUntilChanged()
                .drop(1)
                .collect(chats::setOnline)
        }
    }

    fun shown(online: Boolean) {
        started.value = online
    }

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
