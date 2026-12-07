package com.xenostar.zapfast.feature.onboarding.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.xenostar.zapfast.core.data.ConnectionStatus
import com.xenostar.zapfast.core.data.LinkRepository
import com.xenostar.zapfast.core.data.connectionStatus
import com.xenostar.zapfast.core.designsystem.component.ConnectionBanner
import com.xenostar.zapfast.core.designsystem.component.EmptyState
import com.xenostar.zapfast.core.designsystem.generated.ZapIcons
import com.xenostar.zapfast.core.designsystem.type.ZapType
import com.xenostar.zapfast.feature.onboarding.R
import com.xenostar.zapfast.feature.onboarding.sync.SyncCard
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/** What Home shows until the chat list (spec 007): the connection's words, and the sync while it runs with a figure. */
data class HomeUiState(val status: ConnectionStatus = ConnectionStatus.Connecting, val syncPercent: Int? = null)

/** Home's state from the core's state, the network and the sync. */
@HiltViewModel
class HomeViewModel
@Inject
constructor(repository: LinkRepository) : ViewModel() {
    val state: StateFlow<HomeUiState> =
        combine(repository.state, repository.usableNetwork, repository.sync) { core, usable, sync ->
            HomeUiState(
                status = connectionStatus(core, usable),
                syncPercent = if (sync.running) sync.percent else null
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), HomeUiState())

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}

/** Home with its view model. */
@Composable
fun HomeRoute(viewModel: HomeViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    HomeScreen(state)
}

/** Home until item 7 (spec 007): "Chats", the connection banner, the sync card while it runs, an empty state. */
@Composable
fun HomeScreen(state: HomeUiState) {
    val icon =
        when (state.status) {
            ConnectionStatus.WaitingForNetwork -> ZapIcons.CloudOff
            ConnectionStatus.CantConnect -> ZapIcons.Error
            else -> null
        }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                stringResource(R.string.home_title),
                Modifier.padding(start = 4.dp, top = 56.dp),
                style = ZapType.screenTitle
            )
            ConnectionBanner(
                visible = state.status != ConnectionStatus.Connected,
                text = stringResource(state.status.text),
                icon = icon,
                loading = icon == null
            )
            if (state.syncPercent != null) SyncCard(state.syncPercent, finished = false)
            EmptyState(
                icon = ZapIcons.Chat,
                title = stringResource(R.string.home_empty_title),
                body = stringResource(R.string.home_empty_body),
                modifier = Modifier.padding(top = 48.dp)
            )
        }
    }
}
