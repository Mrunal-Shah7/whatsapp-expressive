package com.xenostar.zapfast.feature.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xenostar.zapfast.core.designsystem.expressive.ZapButton
import com.xenostar.zapfast.core.designsystem.expressive.ZapButtonSize
import com.xenostar.zapfast.core.designsystem.expressive.ZapButtonStyle
import com.xenostar.zapfast.core.designsystem.expressive.ZapIconButton
import com.xenostar.zapfast.core.designsystem.generated.ZapIcon
import com.xenostar.zapfast.core.designsystem.generated.ZapIcons
import com.xenostar.zapfast.core.designsystem.icons.painter
import com.xenostar.zapfast.core.designsystem.type.withAxes
import java.util.Locale

/** DESIGN §6: the primary CTA, its words at 18 sp and weight 700. */
@Composable
internal fun PrimaryCta(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tonal: Boolean = false,
    trailing: ZapIcon? = null
) = ZapButton(
    onClick,
    modifier.fillMaxWidth(),
    ZapButtonSize.Primary,
    if (tonal) ZapButtonStyle.Tonal else ZapButtonStyle.Filled,
    enabled
) {
    Text(text, style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp).withAxes(CTA_WEIGHT))
    if (trailing != null) {
        Icon(trailing.painter(), null, Modifier.padding(start = 12.dp).size(24.dp))
    }
}

/** The back arrow and the step label of Permissions and Link. */
@Composable
internal fun StepHeader(step: String, onBack: () -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        ZapIconButton(ZapIcons.ArrowBack, stringResource(R.string.link_back), onBack)
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.End) {
            Text(
                step,
                Modifier.padding(end = 8.dp),
                style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 1.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** "m:ss" for a countdown. */
internal fun countdown(seconds: Int): String {
    val left = seconds.coerceAtLeast(0)
    return String.format(Locale.ROOT, "%d:%02d", left / SECONDS_PER_MINUTE, left % SECONDS_PER_MINUTE)
}

private const val SECONDS_PER_MINUTE = 60
private const val CTA_WEIGHT = 700
