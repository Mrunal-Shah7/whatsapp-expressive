package com.xenostar.zapfast.feature.onboarding.link

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.xenostar.zapfast.core.designsystem.expressive.ZapButton
import com.xenostar.zapfast.core.designsystem.expressive.ZapIconButton
import com.xenostar.zapfast.core.designsystem.generated.ZapIcons
import com.xenostar.zapfast.core.designsystem.theme.contrastBorder
import com.xenostar.zapfast.core.designsystem.type.ZapType
import com.xenostar.zapfast.core.designsystem.type.tabular
import com.xenostar.zapfast.feature.onboarding.R
import com.xenostar.zapfast.feature.onboarding.countdown

/**
 * The pairing code with its countdown and copy button, or "Code expired" (DESIGN §8). The code is always whole and on
 * one line: where it does not fit, its letters get smaller (spec 027).
 */
@Composable
internal fun CodeCard(state: LinkUiState, actions: LinkActions) {
    val colors = MaterialTheme.colorScheme
    Surface(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = colors.primaryContainer,
        border = contrastBorder()
    ) {
        Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 18.dp)) {
            Text(
                stringResource(R.string.link_code_heading),
                style = MaterialTheme.typography.labelLarge,
                color = colors.onPrimaryContainer
            )
            val code = state.code
            if (code == null) {
                Text(
                    stringResource(R.string.link_code_expired),
                    Modifier.padding(top = 8.dp),
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.onPrimaryContainer
                )
                ZapButton(actions.onGetCode, Modifier.padding(top = 12.dp), enabled = state.canGetCode) {
                    Text(stringResource(R.string.link_get_new_code))
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        code.text.chunked(CODE_HALF).joinToString("-"),
                        Modifier.weight(1f),
                        color = colors.onPrimaryContainer,
                        autoSize = TextAutoSize.StepBased(SmallestCode, LargestCode, CodeStep),
                        maxLines = 1,
                        softWrap = false,
                        style = ZapType.pairingCode.copy(letterSpacing = CodeSpacing, lineHeight = CodeLine)
                    )
                    ZapIconButton(
                        ZapIcons.ContentCopy,
                        stringResource(R.string.link_copy_code),
                        { actions.onCopy(code.text) },
                        tint = colors.onPrimaryContainer,
                        container = Color.White.copy(alpha = COPY_SCRIM)
                    )
                }
                Text(
                    stringResource(R.string.link_new_code_in, countdown(code.secondsLeft)),
                    Modifier.padding(top = 6.dp),
                    style = MaterialTheme.typography.bodyMedium.tabular(),
                    color = colors.onPrimaryContainer
                )
            }
        }
    }
}

private const val CODE_HALF = 4
private const val COPY_SCRIM = 0.14f

// Where the code fits it has the size of `ZapType.pairingCode`. Its spacing (3 sp) and line (40 sp) shrink with it.
private val LargestCode = 36.sp
private val SmallestCode = 8.sp
private val CodeStep = 0.25.sp
private val CodeSpacing = (3f / 36f).em
private val CodeLine = (40f / 36f).em
