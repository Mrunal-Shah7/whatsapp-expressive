package com.xenostar.zapfast.feature.conversation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.xenostar.zapfast.core.designsystem.component.ShapeAvatar
import com.xenostar.zapfast.core.designsystem.component.sharedAvatar
import com.xenostar.zapfast.core.designsystem.expressive.ZapIconButton
import com.xenostar.zapfast.core.designsystem.generated.ZapIcons
import com.xenostar.zapfast.core.designsystem.theme.contrastOutline
import java.time.ZoneId

private val AvatarSize = 40.dp
private val BarRadius = 28.dp

/** The conversation's top bar (spec 016): back, the avatar with its online dot, the name and the status line. */
@Composable
@Suppress("LongParameterList")
internal fun TopBar(
    state: ConversationUiState,
    chatId: String,
    formats: ConvFormats,
    nowMs: Long,
    zone: ZoneId,
    onBack: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .contrastOutline(RoundedCornerShape(bottomStart = BarRadius, bottomEnd = BarRadius))
            .clip(RoundedCornerShape(bottomStart = BarRadius, bottomEnd = BarRadius))
            .background(colors.surfaceContainer)
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(horizontal = 4.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ZapIconButton(ZapIcons.ArrowBack, stringResource(R.string.conv_back), onBack, tint = colors.onSurface)
        Box {
            ShapeAvatar(chatId, state.title, AvatarSize, Modifier.sharedAvatar("avatar-$chatId"))
            if (state.online) {
                Box(
                    Modifier
                        .align(Alignment.BottomEnd)
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(colors.surfaceContainer)
                        .padding(2.dp)
                        .clip(CircleShape)
                        .background(colors.tertiary)
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                state.title,
                style = MaterialTheme.typography.titleMedium,
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val line = statusText(state.status, formats, nowMs, zone)
            if (line != null) {
                val active = state.status !is StatusLine.Members && state.status !is StatusLine.LastSeenAt
                Text(
                    line,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (active) colors.primary else colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(Modifier.width(12.dp))
    }
}

// One branch per kind of status line.
@Suppress("CyclomaticComplexMethod")
@Composable
private fun statusText(status: StatusLine, formats: ConvFormats, nowMs: Long, zone: ZoneId): String? = when (status) {
    StatusLine.None -> null

    StatusLine.Online -> stringResource(R.string.conv_online)

    is StatusLine.Typing ->
        status.who?.let { stringResource(R.string.conv_member_typing, it) } ?: stringResource(R.string.conv_typing)

    is StatusLine.Recording ->
        status.who?.let { stringResource(R.string.conv_member_recording, it) }
            ?: stringResource(R.string.conv_recording)

    is StatusLine.Several -> pluralStringResource(R.plurals.conv_typing_several, status.count, status.count)

    is StatusLine.Members -> status.text

    is StatusLine.LastSeenAt ->
        when (val seen = lastSeen(status.ms, nowMs, zone, formats)) {
            is LastSeen.Today -> stringResource(R.string.conv_last_seen_today, seen.time)
            is LastSeen.Yesterday -> stringResource(R.string.conv_last_seen_yesterday, seen.time)
            is LastSeen.On -> stringResource(R.string.conv_last_seen_date, seen.day, seen.time)
        }
}
