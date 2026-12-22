package com.xenostar.zapfast.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.xenostar.zapfast.core.designsystem.expressive.ZapWavyCircularProgress
import com.xenostar.zapfast.core.designsystem.generated.ZapIcon
import com.xenostar.zapfast.core.designsystem.generated.ZapIcons
import com.xenostar.zapfast.core.designsystem.icons.painter
import com.xenostar.zapfast.core.designsystem.theme.OnBlackColors

/** What a media bubble shows over its picture (spec 019, "Bubbles"). Texts come from the caller's resources. */
sealed interface MediaBadge {
    /** Not downloaded: the download arrow and the size when known. */
    data class Download(val size: String?) : MediaBadge

    /** Downloading: [fraction] 0..1, or unknown; [cancel] draws the close icon a tap cancels with. */
    data class Progress(val fraction: Float?, val cancel: Boolean) : MediaBadge

    /** Failed: a tap tries again. */
    data class Retry(val label: String) : MediaBadge

    /** WhatsApp's servers no longer have it; a tap asks the phone for it. */
    data class Unavailable(val label: String) : MediaBadge

    /** Words alone, such as for a photo that cannot be shown. */
    data class Note(val label: String) : MediaBadge

    /** A downloaded video, not playing. */
    data object Play : MediaBadge

    data object None : MediaBadge
}

/** The scrim the badges sit on: black at 55% over any picture, in both themes (DESIGN §8 "Media bubble"). */
val MediaScrim = Color.Black.copy(alpha = 0.55f)

private val BadgeSize = 48.dp

/** A media bubble's state over its picture: a dark circle or pill, white content. */
@Composable
fun MediaStateBadge(badge: MediaBadge, modifier: Modifier = Modifier) {
    when (badge) {
        is MediaBadge.Download ->
            if (badge.size == null) {
                Circle(ZapIcons.Download, modifier)
            } else {
                Pill(ZapIcons.Download, badge.size, modifier)
            }

        is MediaBadge.Progress ->
            Box(modifier.size(BadgeSize).clip(CircleShape).background(MediaScrim), Alignment.Center) {
                OnBlackColors { ZapWavyCircularProgress(badge.fraction, Modifier.size(BadgeSize - 6.dp)) }
                if (badge.cancel) {
                    Icon(ZapIcons.Close.painter(), contentDescription = null, tint = Color.White)
                }
            }

        is MediaBadge.Retry -> Pill(ZapIcons.Autorenew, badge.label, modifier)

        is MediaBadge.Unavailable -> Pill(ZapIcons.Autorenew, badge.label, modifier)

        is MediaBadge.Note -> Pill(null, badge.label, modifier)

        MediaBadge.Play -> Circle(ZapIcons.PlayArrow, modifier)

        MediaBadge.None -> Unit
    }
}

@Composable
private fun Circle(icon: ZapIcon, modifier: Modifier) {
    Box(modifier.size(BadgeSize).clip(CircleShape).background(MediaScrim), Alignment.Center) {
        Icon(icon.painter(), contentDescription = null, tint = Color.White)
    }
}

@Composable
private fun Pill(icon: ZapIcon?, text: String, modifier: Modifier) {
    Row(
        modifier
            .clip(CircleShape)
            .background(MediaScrim)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(icon.painter(), contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
        }
        Text(text, color = Color.White, style = MaterialTheme.typography.labelLarge)
    }
}

/** A chip at a picture's bottom start: a video's length or "GIF". */
@Composable
fun MediaChip(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        color = Color.White,
        style = MaterialTheme.typography.labelMedium,
        modifier = modifier
            .clip(CircleShape)
            .background(MediaScrim)
            .padding(horizontal = 8.dp, vertical = 2.dp)
    )
}
