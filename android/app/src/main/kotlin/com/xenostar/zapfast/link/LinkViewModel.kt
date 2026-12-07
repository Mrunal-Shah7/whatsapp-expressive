package com.xenostar.zapfast.link

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.xenostar.zapfast.core.data.LinkRepository
import com.xenostar.zapfast.core.model.CoreState
import com.xenostar.zapfast.core.model.LinkStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** What the link screen shows (spec 004). */
data class LinkUiState(
    val status: StatusLine,
    val digits: String = "",
    val pending: Boolean = false,
    val code: String? = null,
    val error: String? = null
) {
    val canRequest: Boolean get() = canRequest(digits, pending)
}

@HiltViewModel
class LinkViewModel
@Inject
constructor(private val links: LinkRepository) : ViewModel() {
    private val digits = MutableStateFlow("")
    private val pending = MutableStateFlow(false)
    private val code = MutableStateFlow<String?>(null)
    private val error = MutableStateFlow<String?>(null)

    val uiState: StateFlow<LinkUiState> =
        combine(links.state, digits, pending, code, error) { state, digits, pending, code, error ->
            LinkUiState(statusLine(state), digits, pending, code, error)
        }.stateIn(viewModelScope, SharingStarted.Eagerly, LinkUiState(statusLine(links.state.value)))

    init {
        viewModelScope.launch {
            links.state.collect { state ->
                val newCode = ((state as? CoreState.Running)?.link as? LinkStatus.Unlinked)?.code?.code
                // A code different from the one shown answers the pending request and replaces it.
                if (newCode != null && newCode != code.value) {
                    code.value = newCode
                    pending.value = false
                }
            }
        }
        viewModelScope.launch {
            links.errors.collect { message ->
                error.value = message
                pending.value = false
            }
        }
    }

    fun onNumberChanged(text: String) {
        digits.value = phoneDigits(text)
    }

    fun onRequestCode() {
        if (!canRequest(digits.value, pending.value)) return
        pending.value = true
        error.value = null
        // A new request replaces the shown code (spec 004): the old one is spent once the core asks again.
        code.value = null
        links.requestPairingCode(digits.value)
    }
}
