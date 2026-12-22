package com.xenostar.zapfast.core.designsystem.expressive

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.xenostar.zapfast.core.designsystem.generated.ZapIcon
import com.xenostar.zapfast.core.designsystem.icons.painter
import com.xenostar.zapfast.core.designsystem.theme.contrastOutline

private val SmallFabSize = 40.dp
internal val SmallFabRest = 12.dp
internal val SmallFabPressed = 8.dp

/** The 40 dp floating button (the conversation's jump to the newest message), corners 12 → 8 pressed (DESIGN §6). */
@Composable
fun ZapSmallFab(icon: ZapIcon, label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val source = remember { MutableInteractionSource() }
    val shape = PressShape(pressProgress(source), SmallFabRest, SmallFabPressed)
    SmallFloatingActionButton(
        onClick = onClick,
        modifier = modifier.semantics { contentDescription = label },
        shape = shape,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        interactionSource = source
    ) {
        // The line goes on the button's own 40 dp: its modifier is 48 dp wide, the touch area.
        Box(Modifier.size(SmallFabSize).contrastOutline(shape), contentAlignment = Alignment.Center) {
            Icon(icon.painter(), contentDescription = null)
        }
    }
}
