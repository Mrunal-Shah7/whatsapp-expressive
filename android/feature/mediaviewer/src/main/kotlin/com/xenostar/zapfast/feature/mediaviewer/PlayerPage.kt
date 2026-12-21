package com.xenostar.zapfast.feature.mediaviewer

import android.content.pm.ActivityInfo
import androidx.activity.compose.LocalActivity
import androidx.annotation.OptIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.compose.PlayerSurface
import com.xenostar.zapfast.core.data.PipParams
import com.xenostar.zapfast.core.designsystem.expressive.ZapPlayPauseButton
import com.xenostar.zapfast.core.designsystem.expressive.ZapWavySeekBar
import com.xenostar.zapfast.core.designsystem.generated.ZapIcons
import com.xenostar.zapfast.core.designsystem.icons.painter
import java.io.File
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

private val Speeds = listOf(1f, 1.5f, 2f, 0.5f)
private const val SEEK_MS = 10_000L
private const val TICK_MS = 250L
private const val HIDE_AFTER_MS = 3_000L
private const val MS_PER_SECOND = 1_000L
private const val SECONDS_PER_MINUTE = 60L

/** Media3's decoding errors: the file is there but this phone cannot play it. */
private val DecodingErrors =
    PlaybackException.ERROR_CODE_DECODER_INIT_FAILED..PlaybackException.ERROR_CODE_DECODING_RESOURCES_RECLAIMED

/** "0:42", "2:15": the player's times. */
fun playerTime(ms: Long): String {
    val seconds = ms / MS_PER_SECOND
    return "%d:%02d".format(seconds / SECONDS_PER_MINUTE, seconds % SECONDS_PER_MINUTE)
}

/** What a video page tells the screen and the picture-in-picture window (plan 019, "Player"). */
class PlayerHooks(
    val onPip: (PipParams?) -> Unit = {},
    val onEnterPip: () -> Unit = {},
    val onCantPlay: () -> Unit = {},
    val playPause: Flow<Unit> = emptyFlow()
)

/**
 * A downloaded video full screen (plan 019, "Player"): its own player, released when the page leaves, starting at
 * [startMs] when [opened]. The controls hide [HIDE_AFTER_MS] after playback starts and come back with [controls].
 */
// One player and its controls; split, the player would be passed to each part.
@Suppress("LongMethod", "CyclomaticComplexMethod")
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
    caption: String? = null,
    above: Dp = 0.dp
) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val latest by rememberUpdatedState(hooks)
    var playing by remember { mutableStateOf(false) }
    var position by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(0L) }
    var speed by remember { mutableFloatStateOf(1f) }
    var muted by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var landscape by remember { mutableStateOf(false) }
    val player = remember(path) {
        ExoPlayer.Builder(context).setSeekBackIncrementMs(SEEK_MS).setSeekForwardIncrementMs(SEEK_MS).build().apply {
            setAudioAttributes(
                AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(),
                true
            )
            setHandleAudioBecomingNoisy(true)
            setMediaItem(MediaItem.fromUri(File(path).toURI().toString()))
            if (opened && startMs > 0) seekTo(startMs)
            prepare()
            playWhenReady = opened
        }
    }
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                playing = isPlaying
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                duration = player.duration.coerceAtLeast(0L)
                if (playbackState == Player.STATE_ENDED) onControls(true)
            }

            override fun onPlayerError(error: PlaybackException) {
                failed = error.errorCode in DecodingErrors
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
            latest.onPip(null)
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }
    LaunchedEffect(player) {
        while (true) {
            position = player.currentPosition
            delay(TICK_MS)
        }
    }
    LaunchedEffect(playing, controls) {
        if (playing && controls) {
            delay(HIDE_AFTER_MS)
            onControls(false)
        }
    }
    LaunchedEffect(playing, player.videoSize) {
        val size = player.videoSize
        latest.onPip(PipParams(playing, size.width.coerceAtLeast(1), size.height.coerceAtLeast(1)))
    }

    fun toggle() {
        if (player.playbackState == Player.STATE_ENDED) player.seekTo(0)
        if (player.isPlaying) player.pause() else player.play()
    }
    LaunchedEffect(player) { latest.playPause.collect { toggle() } }

    Box(modifier.fillMaxSize()) {
        PlayerSurface(player = player, modifier = Modifier.fillMaxSize())
        if (failed) {
            Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(stringResource(R.string.player_cant_play), color = Color.White)
                TextButton(onClick = { latest.onCantPlay() }) { Text(stringResource(R.string.viewer_open_with)) }
            }
        }
        if (controls && !pipActive && !failed) {
            ZapPlayPauseButton(
                playing = playing,
                label = stringResource(if (playing) R.string.player_pause else R.string.player_play),
                onClick = ::toggle,
                modifier = Modifier.align(Alignment.Center)
            )
            Column(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .then(if (above > 0.dp) Modifier.padding(bottom = above) else Modifier.navigationBarsPadding())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // DESIGN §11 "VideoPlayer": the caption, the seek bar between the times, then the buttons.
                caption?.let {
                    Text(
                        it,
                        color = Color.White,
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = CAPTION_LINES,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(playerTime(position), color = Color.White, style = MaterialTheme.typography.labelLarge)
                    ZapWavySeekBar(
                        positionMs = position,
                        durationMs = duration,
                        positionText = playerTime(position),
                        onSeek = { position = it },
                        onSeekFinished = { player.seekTo(position) },
                        modifier = Modifier.weight(1f)
                    )
                    Text(playerTime(duration), color = Color.White, style = MaterialTheme.typography.labelLarge)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = {
                        speed = Speeds[(Speeds.indexOf(speed) + 1) % Speeds.size]
                        player.setPlaybackSpeed(speed)
                    }) {
                        Text("${speed.toString().removeSuffix(".0")}×", color = Color.White)
                    }
                    Row(Modifier.weight(1f), horizontalArrangement = Arrangement.Center) {
                        IconButton(onClick = { player.seekBack() }) {
                            Icon(
                                ZapIcons.Replay10.painter(),
                                stringResource(R.string.player_back10),
                                tint = Color.White
                            )
                        }
                        IconButton(onClick = { player.seekForward() }) {
                            Icon(
                                ZapIcons.Forward10.painter(),
                                stringResource(R.string.player_forward10),
                                tint = Color.White
                            )
                        }
                    }
                    Row {
                        IconButton(onClick = {
                            muted = !muted
                            player.volume = if (muted) 0f else 1f
                        }) {
                            Icon(
                                (if (muted) ZapIcons.VolumeOff else ZapIcons.VolumeUp).painter(),
                                stringResource(if (muted) R.string.player_unmute else R.string.player_mute),
                                tint = Color.White
                            )
                        }
                        IconButton(onClick = {
                            landscape = !landscape
                            activity?.requestedOrientation =
                                if (landscape) {
                                    ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                                } else {
                                    ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                                }
                        }) {
                            Icon(
                                ZapIcons.ScreenRotation.painter(),
                                stringResource(R.string.player_rotate),
                                tint = Color.White
                            )
                        }
                    }
                }
            }
        }
    }
}
