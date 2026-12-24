package com.xenostar.zapfast.feature.onboarding.sync

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.xenostar.zapfast.core.data.LinkRepository
import com.xenostar.zapfast.core.model.SyncState
import com.xenostar.zapfast.feature.onboarding.MainKey
import com.xenostar.zapfast.feature.onboarding.Navigate
import com.xenostar.zapfast.feature.onboarding.link.EnteredCountry
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What Syncing shows: the number line, the percentage (null before the first), and whether the sync finished. */
data class SyncUiState(val number: String? = null, val percent: Int? = null, val finished: Boolean = false) {
    override fun toString(): String = "SyncUiState(number=${number != null}, percent=$percent, finished=$finished)"
}

/**
 * Syncing (spec 007, F-ONB-7). The shown figure never goes down. The sync is finished when the core stops syncing
 * after it ran, when the first state seen is already stopped with a figure, or when nothing arrives for 20 s (the
 * core's own quiet time).
 */
@HiltViewModel
class SyncingViewModel
@Inject
constructor(repository: LinkRepository, entered: EnteredCountry) : ViewModel() {
    private val mutableState = MutableStateFlow(SyncUiState())
    val state: StateFlow<SyncUiState> = mutableState.asStateFlow()

    private val moves = Channel<Navigate>(Channel.BUFFERED)
    val effects: Flow<Navigate> = moves.receiveAsFlow()

    // Without a replay: a sync that ends while nobody listens is not told later (spec 027).
    private val ended = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /** A sync seen running has ended, while this screen is the user's; once. */
    val completed: SharedFlow<Unit> = ended.asSharedFlow()

    private var sawRunning = false
    private var told = false
    private var first = true

    init {
        viewModelScope.launch {
            repository.ownNumber.collect { digits ->
                mutableState.update { it.copy(number = displayNumber(digits, entered.code)) }
            }
        }
        viewModelScope.launch {
            repository.sync.collectLatest { sync ->
                onSync(sync)
                // The 20 s fallback runs only while nothing is syncing: a running sync ends only when the core says so.
                if (!mutableState.value.finished && !sync.running) {
                    delay(QUIET_MILLIS)
                    finish()
                }
            }
        }
    }

    fun onOpenChats() {
        told = true
        viewModelScope.launch { moves.send(Navigate(MainKey, replace = true)) }
    }

    private fun onSync(sync: SyncState) {
        val wasFirst = first
        first = false
        sync.percent?.let { percent ->
            mutableState.update { it.copy(percent = maxOf(it.percent ?: 0, percent.coerceIn(0, FULL))) }
        }
        when {
            sync.running -> sawRunning = true

            sawRunning -> {
                finish()
                if (!told) ended.tryEmit(Unit)
                told = true
            }

            wasFirst && sync.percent != null -> finish()
        }
    }

    private fun finish() = mutableState.update { it.copy(percent = FULL, finished = true) }

    private companion object {
        const val FULL = 100
        const val QUIET_MILLIS = 20_000L
    }
}
