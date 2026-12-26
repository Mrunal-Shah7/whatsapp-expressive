package com.xenostar.zapfast.feature.mediaviewer

import android.content.pm.ActivityInfo
import androidx.activity.compose.LocalActivity
import androidx.annotation.OptIn
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.compose.PlayerSurface
import com.xenostar.zapfast.core.data.PipParams
import com.xenostar.zapfast.core.designsystem.expressive.ZapButton
import com.xenostar.zapfast.core.designsystem.expressive.ZapButtonStyle
import com.xenostar.zapfast.core.designsystem.expressive.ZapIconButton
import com.xenostar.zapfast.core.designsystem.expressive.ZapPlayPauseButton
import com.xenostar.zapfast.core.designsystem.expressive.ZapSoundButton
import com.xenostar.zapfast.core.designsystem.expressive.ZapWavySeekBar
import com.xenostar.zapfast.core.designsystem.generated.ZapIcon
import com.xenostar.zapfast.core.designsystem.generated.ZapIcons
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

private const val TICK_MS = 250L
private const val HIDE_AFTER_MS = 3_000L
private const val MS_PER_SECOND = 1_000L
private const val SECONDS_PER_MINUTE = 60L

/** "0:42", "2:15": the player's times. */
fun playerTime(ms: Long): String {
    val seconds = ms / MS_PER_SECOND
    return "%d:%02d".format(seconds / SECONDS_PER_MINUTE, seconds % SECONDS_PER_MINUTE)
}

/** Hands each page's player to a test. */
internal val LocalOnPlayback = staticCompositionLocalOf<(VideoPlayback) -> Unit> { {} }

/** What a video page tells the screen and the picture-in-picture window (plan 019, "Player"). */
class PlayerHooks(
    val onPip: (PipParams?) -> Unit = {},
    val onCantPlay: () -> Unit = {},
    val onCaption: () -> Unit = {},
    /** The player was made: the opened video starts by itself once, not again when swiped back to. */
    val onStarted: () -> Unit = {},
    val playPause: Flow<Unit> = emptyFlow(),
    val sound: VideoSound = VideoSound()
)

/** One sound at a time in ZapFast (change 029). */
class VideoSound(
    /** Whether the video is heard: it plays, and is not muted. */
    val onSounding: (Boolean) -> Unit = {},
    /** Another sound has started. */
    val quiet: Flow<Unit> = emptyFlow()
)

@Composable
private fun OneSoundEffects(playback: VideoPlayback, active: Boolean, sound: VideoSound) {
    val latest by rememberUpdatedState(sound)
    val heard = active && playback.playing && !playback.muted
    DisposableEffect(playback, heard) {
        if (heard) latest.onSounding(true)
        onDispose { if (heard) latest.onSounding(false) }
    }
    LaunchedEffect(playback) { latest.quiet.collect { if (!playback.muted) playback.player.pause() } }
}

/**
 * A downloaded video full screen (plan 019, "Player"): its own player, released when the page leaves, starting at
 * [startMs] when [opened]. The controls hide [HIDE_AFTER_MS] after playback starts and come back with [controls].
 * Only the [active] page, the one the pager rests on, plays and speaks to the picture-in-picture window.
 */
@Suppress("LongParameterList")
@OptIn(UnstableApi::class)
@Composable
internal fun PlayerPage(
    path: String,
    opened: Boolean,
    startMs: Long,
    controls: Boolean,
    onControls: (Boolean) -> Unit,
    hooks: PlayerHooks,
    pipActive: Boolean,
    modifier: Modifier = Modifier,
    active: Boolean = true,
    caption: String? = null,
    above: Dp = 0.dp
) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val latest by rememberUpdatedState(hooks)
    val latestControls by rememberUpdatedState(onControls)
    val shown by rememberUpdatedState(controls)
    val onPlayback = LocalOnPlayback.current
    // Where the video is, for when a screen over the viewer goes again (change 022). Never drawn, so not a state.
    val left = rememberSaveable(path) { longArrayOf(0L) }
    val current by rememberUpdatedState(active)
    val playback = remember(path) {
        val player = videoPlayer(context, path, if (opened) startMs else left[0], play = opened)
        VideoPlayback(player, onEnded = { latestControls(true) }).also(onPlayback)
    }
    DisposableEffect(playback) {
        playback.player.addListener(playback)
        latest.onStarted()
        onDispose {
            playback.player.removeListener(playback)
            playback.player.release()
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }
    // Off screen, the picture-in-picture window closed included: nothing is composed there, so the viewer cannot close
    // and release the player until ZapFast is opened again. Picture-in-picture itself only pauses the activity.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { playback.player.pause() }
    LaunchedEffect(playback) {
        while (true) {
            playback.tick()
            left[0] = if (current) playback.position else 0L
            delay(TICK_MS)
        }
    }
    LaunchedEffect(playback.playing, controls) {
        if (playback.playing && controls) {
            delay(HIDE_AFTER_MS)
            latestControls(false)
        }
    }
    LaunchedEffect(playback, active) {
        if (active) latest.playPause.collect { playback.toggle() } else playback.player.pause()
    }
    OneSoundEffects(playback, active, hooks.sound)
    LaunchedEffect(playback, active, playback.playing, playback.size) {
        val size = playback.size
        if (active) {
            latest.onPip(PipParams(playback.playing, size.width.coerceAtLeast(1), size.height.coerceAtLeast(1)))
        }
    }

    Box(modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { latestControls(!shown) } }) {
        PlayerSurface(player = playback.player, modifier = Modifier.fillMaxSize())
        if (playback.failed) {
            Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(stringResource(R.string.player_cant_play), color = Color.White)
                ZapButton({ latest.onCantPlay() }, style = ZapButtonStyle.Text) {
                    Text(stringResource(R.string.viewer_open_with))
                }
            }
        } else if (controls && !pipActive) {
            ZapPlayPauseButton(
                playing = playback.playing,
                label = stringResource(if (playback.playing) R.string.player_pause else R.string.player_play),
                onClick = playback::toggle,
                modifier = Modifier.align(Alignment.Center)
            )
            Controls(
                playback,
                caption,
                onCaption = { latest.onCaption() },
                Modifier
                    .align(Alignment.BottomCenter)
                    .then(if (above > 0.dp) Modifier.padding(bottom = above) else Modifier.navigationBarsPadding())
            )
        }
    }
}

/** DESIGN §11 "VideoPlayer": the caption, the seek bar between the times, then the buttons. */
@Composable
private fun Controls(playback: VideoPlayback, caption: String?, onCaption: () -> Unit, modifier: Modifier) {
    Column(modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        caption?.let {
            Text(
                it,
                color = Color.White,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = CAPTION_LINES,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.clickable(onClick = onCaption)
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val position = playerTime(playback.position)
            Text(position, color = Color.White, style = MaterialTheme.typography.labelLarge)
            ZapWavySeekBar(
                positionMs = playback.position,
                durationMs = playback.duration,
                positionText = position,
                onSeek = playback::seek,
                onSeekFinished = playback::seekFinished,
                modifier = Modifier.weight(1f)
            )
            Text(playerTime(playback.duration), color = Color.White, style = MaterialTheme.typography.labelLarge)
        }
        Buttons(playback)
    }
}

@Composable
private fun Buttons(playback: VideoPlayback) {
    val activity = LocalActivity.current
    var landscape by remember { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        val speed = playback.speed.toString().removeSuffix(".0")
        val speedWords = stringResource(R.string.player_speed, speed)
        ZapButton(playback::nextSpeed, style = ZapButtonStyle.Text) {
            Text("$speed×", color = Color.White, modifier = Modifier.semantics { contentDescription = speedWords })
        }
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.Center) {
            PlayerButton(ZapIcons.Replay10, R.string.player_back10) { playback.skip(forward = false) }
            PlayerButton(ZapIcons.Forward10, R.string.player_forward10) { playback.skip(forward = true) }
        }
        ZapSoundButton(
            soundOn = !playback.muted,
            soundOnIcon = ZapIcons.VolumeUp,
            soundOffIcon = ZapIcons.VolumeOff,
            label = stringResource(if (playback.muted) R.string.player_unmute else R.string.player_mute),
            onClick = playback::toggleMute,
            tint = Color.White
        )
        PlayerButton(ZapIcons.ScreenRotation, R.string.player_rotate) {
            landscape = !landscape
            activity?.requestedOrientation =
                if (landscape) {
                    ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                } else {
                    ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                }
        }
    }
}

@Composable
private fun PlayerButton(icon: ZapIcon, @StringRes label: Int, onClick: () -> Unit) {
    ZapIconButton(icon, stringResource(label), onClick, tint = Color.White)
}
