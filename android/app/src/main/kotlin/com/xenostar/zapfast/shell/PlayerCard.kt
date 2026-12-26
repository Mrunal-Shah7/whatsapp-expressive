package com.xenostar.zapfast.shell

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.xenostar.zapfast.R
import com.xenostar.zapfast.core.data.voice.VoicePlayback
import com.xenostar.zapfast.core.designsystem.component.FloatingOngoingCard
import com.xenostar.zapfast.core.designsystem.component.ShapeAvatar
import com.xenostar.zapfast.core.designsystem.expressive.ZapIconButton
import com.xenostar.zapfast.core.designsystem.expressive.ZapPlayPauseButton
import com.xenostar.zapfast.core.designsystem.generated.ZapIcons
import com.xenostar.zapfast.core.designsystem.motion.ZapSpeed
import com.xenostar.zapfast.core.designsystem.motion.zapEffects
import com.xenostar.zapfast.core.model.MediaKind
import com.xenostar.zapfast.feature.conversation.lengthText

/** The card's 72 dp, and a gap: the lists end that much higher while it shows. */
internal val PlayerCardRoom = 80.dp
private val NavBarHeight = 88.dp
private val CardShape = RoundedCornerShape(24.dp)
private const val MS = 1_000L

/** What the card says; it changes once a second, not with each position. */
private data class CardWords(
    val chat: String,
    val title: String,
    val voice: Boolean,
    val playing: Boolean,
    val at: Int,
    val of: Int
)

private fun VoicePlayback.words() = CardWords(
    chat.value,
    title,
    kind == MediaKind.Voice,
    playing,
    (positionMs / MS).toInt(),
    (durationMs / MS).toInt()
)

/**
 * What plays after its chat was left (DESIGN §11 "Updates"): above the nav bar, and down in its place when that has
 * slid away.
 */
@Composable
internal fun PlayerCard(voice: ShellVoice, shown: Boolean, barHidden: Boolean, modifier: Modifier = Modifier) {
    val playback = voice.playback.collectAsState()
    val now by remember(voice) { derivedStateOf { playback.value?.words() } }
    // What it said last, while it fades away.
    val last = remember { arrayOfNulls<CardWords>(1) }
    now?.let { last[0] = it }
    val down by animateDpAsState(if (barHidden) NavBarHeight else 0.dp, zapEffects(), label = "card")
    val fade = zapEffects<Float>(ZapSpeed.Slow)
    AnimatedVisibility(shown && now != null, modifier, enter = fadeIn(fade), exit = fadeOut(fade)) {
        val words = last[0] ?: return@AnimatedVisibility
        val label = stringResource(if (words.playing) R.string.pip_pause else R.string.pip_play)
        val what = stringResource(if (words.voice) R.string.card_voice else R.string.card_audio)
        FloatingOngoingCard(
            words.title,
            stringResource(R.string.card_position, what, lengthText(words.at), lengthText(words.of)),
            Modifier
                .offset { IntOffset(0, down.roundToPx()) }
                .padding(horizontal = 12.dp)
                .clip(CardShape)
                .clickable(onClickLabel = stringResource(R.string.card_open), onClick = voice.onOpen),
            leading = { ShapeAvatar(words.chat, words.title, 48.dp) },
            trailing = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ZapPlayPauseButton(
                        words.playing,
                        label,
                        voice.onPlayPause,
                        size = 52.dp,
                        playingRadius = 18.dp,
                        iconSize = 26.dp,
                        container = MaterialTheme.colorScheme.primary,
                        content = MaterialTheme.colorScheme.onPrimary
                    )
                    ZapIconButton(ZapIcons.Close, stringResource(R.string.card_close), voice.onClose)
                }
            }
        )
    }
}
