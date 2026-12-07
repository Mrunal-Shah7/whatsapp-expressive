package com.xenostar.zapfast.feature.onboarding.welcome

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.xenostar.zapfast.core.data.AcknowledgmentStore
import com.xenostar.zapfast.core.data.ConnectionStarter
import com.xenostar.zapfast.feature.onboarding.Navigate
import com.xenostar.zapfast.feature.onboarding.PermissionsKey
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

/**
 * Welcome (spec 007, F-ONB-1). The tick lives as long as the Welcome entry, so Back from Permissions shows it ticked.
 * "Get started" stores the acknowledgment, starts the connection service and opens Permissions.
 */
@HiltViewModel
class WelcomeViewModel
@Inject
constructor(
    private val acknowledgment: AcknowledgmentStore,
    private val starter: ConnectionStarter
) : ViewModel() {
    var checked by mutableStateOf(false)
        private set

    private var starting = false
    private val moves = Channel<Navigate>(Channel.BUFFERED)
    val effects: Flow<Navigate> = moves.receiveAsFlow()

    fun onCheckedChange(value: Boolean) {
        checked = value
    }

    fun onGetStarted() {
        if (!checked || starting) return
        starting = true
        viewModelScope.launch {
            acknowledgment.acknowledge()
            starter.startForScreen()
            moves.send(Navigate(PermissionsKey, replace = false))
            starting = false
        }
    }
}
