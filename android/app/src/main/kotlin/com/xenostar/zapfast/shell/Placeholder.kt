package com.xenostar.zapfast.shell

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.xenostar.zapfast.R
import com.xenostar.zapfast.core.designsystem.component.EmptyState
import com.xenostar.zapfast.core.designsystem.component.ZapLargeTitleBar
import com.xenostar.zapfast.core.designsystem.component.rememberZapLargeTitleBarState
import com.xenostar.zapfast.core.designsystem.generated.ZapIcon

/** A destination that comes in a later item (spec 015): its title and "Coming in a later version" with one line. */
@Composable
fun PlaceholderDestination(title: String, icon: ZapIcon, line: String) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize()) {
            ZapLargeTitleBar(title, rememberZapLargeTitleBarState())
            Box(Modifier.fillMaxSize().padding(bottom = 96.dp), contentAlignment = Alignment.Center) {
                EmptyState(icon, stringResource(R.string.placeholder_title), line)
            }
        }
    }
}
