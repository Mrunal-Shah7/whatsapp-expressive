package com.xenostar.zapfast.feature.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xenostar.zapfast.core.designsystem.generated.ZapIcon
import com.xenostar.zapfast.core.designsystem.generated.ZapIcons
import com.xenostar.zapfast.core.designsystem.icons.painter
import com.xenostar.zapfast.core.designsystem.type.withAxes
import java.util.Locale

/** DESIGN §6: the primary CTA, 64 dp tall, radius 32, `titleMedium` at 18 sp. */
@Composable
internal fun PrimaryCta(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tonal: Boolean = false,
    trailing: ZapIcon? = null
) {
    val shape = RoundedCornerShape(CTA_HEIGHT / 2)
    val content: @Composable () -> Unit = {
        Text(text, style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp).withAxes(CTA_WEIGHT))
        if (trailing != null) {
            Icon(trailing.painter(), null, Modifier.padding(start = 12.dp).size(24.dp))
        }
    }
    val sized = modifier.fillMaxWidth().heightIn(min = CTA_HEIGHT)
    if (tonal) {
        FilledTonalButton(onClick, sized, enabled = enabled, shape = shape) { content() }
    } else {
        Button(onClick, sized, enabled = enabled, shape = shape) { content() }
    }
}

/** The back arrow and the step label of Permissions and Link. */
@Composable
internal fun StepHeader(step: String, onBack: () -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onBack) {
            Icon(ZapIcons.ArrowBack.painter(), stringResource(R.string.link_back))
        }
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
private const val CTA_WEIGHT = 600
internal val CTA_HEIGHT = 64.dp
