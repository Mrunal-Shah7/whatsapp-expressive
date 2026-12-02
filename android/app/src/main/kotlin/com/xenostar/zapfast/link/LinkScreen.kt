package com.xenostar.zapfast.link

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.xenostar.zapfast.R
import com.xenostar.zapfast.core.designsystem.theme.SchemeSource
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme

/** The link status screen (change 004), on ZapTheme since change 005, until item 6 replaces it. */
@Composable
fun LinkRoute(viewModel: LinkViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    LinkScreen(uiState, viewModel::onNumberChanged, viewModel::onRequestCode)
}

@Composable
fun LinkScreen(uiState: LinkUiState, onNumberChanged: (String) -> Unit, onRequestCode: () -> Unit) {
    Surface(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.safeDrawingPadding().padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(text = stringResource(R.string.app_name), style = MaterialTheme.typography.headlineMedium)
            val status = uiState.status
            Text(
                text = status.arg?.let { stringResource(status.text, it) } ?: stringResource(status.text),
                style = MaterialTheme.typography.titleMedium
            )
            OutlinedTextField(
                value = uiState.digits,
                onValueChange = onNumberChanged,
                label = { Text(stringResource(R.string.phone_label)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                modifier = Modifier.fillMaxWidth()
            )
            Button(onClick = onRequestCode, enabled = uiState.canRequest) {
                Text(stringResource(R.string.request_code))
            }
            if (uiState.pending) Text(stringResource(R.string.requesting))
            uiState.code?.let { code ->
                Text(
                    text = stringResource(R.string.pairing_code, code),
                    style = MaterialTheme.typography.headlineSmall
                )
                Text(stringResource(R.string.pairing_test_only))
            }
            uiState.error?.let { message ->
                Text(text = message, color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Preview
@Composable
private fun LinkScreenNotLinkedPreview() {
    ZapTheme(source = SchemeSource.Preview) {
        LinkScreen(LinkUiState(StatusLine(R.string.status_not_linked)), {}, {})
    }
}

@Preview
@Composable
private fun LinkScreenCodePreview() {
    ZapTheme(source = SchemeSource.Preview) {
        LinkScreen(
            LinkUiState(StatusLine(R.string.status_not_linked), digits = "15550001111", code = "ABCD1234"),
            {},
            {}
        )
    }
}
