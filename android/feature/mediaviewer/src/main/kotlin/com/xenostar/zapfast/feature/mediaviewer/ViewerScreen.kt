package com.xenostar.zapfast.feature.mediaviewer

import android.text.format.DateFormat
import androidx.activity.compose.LocalActivity
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.compose.PlayerSurface
import coil3.compose.AsyncImage
import com.xenostar.zapfast.core.data.PipParams
import com.xenostar.zapfast.core.designsystem.component.BlurredPreview
import com.xenostar.zapfast.core.designsystem.component.MediaBadge
import com.xenostar.zapfast.core.designsystem.component.MediaStateBadge
import com.xenostar.zapfast.core.designsystem.component.WindowVisibleEffect
import com.xenostar.zapfast.core.designsystem.component.sharedMedia
import com.xenostar.zapfast.core.designsystem.generated.ZapIcons
import com.xenostar.zapfast.core.designsystem.icons.painter
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme
import com.xenostar.zapfast.core.model.DownloadFailure
import com.xenostar.zapfast.core.model.DownloadState
import com.xenostar.zapfast.core.model.MediaKind
import com.xenostar.zapfast.core.model.ViewerRequest
import java.io.File
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

private const val MAX_ZOOM = 4f
private const val DOUBLE_TAP_ZOOM = 2.5f
private const val PERCENT = 100f
private val CloseDistance = 120.dp

/** What the viewer needs from the shell and the activity (plan 019). */
class ViewerHooks(
    val pipActive: Boolean = false,
    val onPip: (PipParams?) -> Unit = {},
    val onEnterPip: () -> Unit = {},
    /** The picture-in-picture window's play/pause action. */
    val playPause: Flow<Unit> = emptyFlow()
)

/** The full-screen viewer for [request] (spec 019, "Viewer"), with its view model. */
@Composable
fun MediaViewerRoute(request: ViewerRequest, onBack: () -> Unit, hooks: ViewerHooks = ViewerHooks()) {
    val viewModel =
        hiltViewModel<ViewerViewModel, ViewerViewModel.Factory>(key = request.toKey()) { it.create(request) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val latestBack by rememberUpdatedState(onBack)
    LaunchedEffect(state.closed) { if (state.closed) latestBack() }
    WindowVisibleEffect(viewModel::visible)
    ViewerScreen(
        state = state,
        startMs = request.startMs,
        onBack = onBack,
        onDownload = viewModel::download,
        onOpenWith = { viewModel.openWith(it) },
        hooks = hooks
    )
}

private fun ViewerRequest.toKey() = "viewer:${chat.value}:$messageId"

/** The viewer's content (spec 019): black, the item, and the bars a tap shows or hides. */
@Suppress("LongParameterList")
@Composable
fun ViewerScreen(
    state: ViewerUiState,
    startMs: Long,
    onBack: () -> Unit,
    onDownload: (String) -> Unit,
    onOpenWith: (ViewerItem) -> Unit,
    modifier: Modifier = Modifier,
    hooks: ViewerHooks = ViewerHooks()
) {
    val item = state.items.firstOrNull { it.id == state.current } ?: state.items.firstOrNull()
    var bars by remember { mutableStateOf(true) }
    var dragY by remember { mutableFloatStateOf(0f) }
    var zoomed by remember { mutableStateOf(false) }
    val closeAt = with(LocalDensity.current) { CloseDistance.toPx() }
    SystemBars(visible = bars && !hooks.pipActive)
    Box(
        modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(zoomed) {
                if (zoomed) return@pointerInput
                detectVerticalDragGestures(
                    onDragEnd = { if (abs(dragY) > closeAt) onBack() else dragY = 0f },
                    onDragCancel = { dragY = 0f }
                ) { _, amount -> dragY += amount }
            }
    ) {
        Box(Modifier.fillMaxSize().offset { IntOffset(0, dragY.roundToInt()) }) {
            if (item != null) {
                ItemPage(
                    item,
                    state.downloads[item.id],
                    startMs,
                    bars,
                    onBars = { bars = it },
                    onZoom = { zoomed = it },
                    onDownload = { onDownload(item.id) },
                    onOpenWith = { onOpenWith(item) },
                    hooks = hooks
                )
            }
        }
        if (bars && !hooks.pipActive && item != null) {
            TopScrim(item, onBack, Modifier.align(Alignment.TopCenter))
            item.caption?.takeIf { item.kind != MediaKind.Video }?.let {
                Caption(it, Modifier.align(Alignment.BottomCenter))
            }
        }
    }
}

/** The shown item: its download state, the player, the GIF or the zoomable photo. */
@Suppress("LongParameterList")
@Composable
private fun ItemPage(
    item: ViewerItem,
    download: DownloadState?,
    startMs: Long,
    bars: Boolean,
    onBars: (Boolean) -> Unit,
    onZoom: (Boolean) -> Unit,
    onDownload: () -> Unit,
    onOpenWith: () -> Unit,
    hooks: ViewerHooks
) {
    val path = item.path
    when {
        path == null -> NotDownloaded(item, download, onDownload)

        item.kind == MediaKind.Video ->
            PlayerPage(
                path = path,
                opened = true,
                startMs = startMs,
                controls = bars,
                onControls = onBars,
                hooks = PlayerHooks(hooks.onPip, hooks.onEnterPip, onOpenWith, hooks.playPause),
                pipActive = hooks.pipActive
            )

        item.kind == MediaKind.Gif -> GifPage(item.id, path) { onBars(!bars) }

        else -> PhotoPage(item, onZoom = onZoom, onTap = { onBars(!bars) }, onOpenWith = onOpenWith)
    }
}

@Composable
private fun SystemBars(visible: Boolean) {
    val window = LocalActivity.current?.window ?: return
    DisposableEffect(window, visible) {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (visible) {
            controller.show(
                WindowInsetsCompat.Type.systemBars()
            )
        } else {
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }
        onDispose { controller.show(WindowInsetsCompat.Type.systemBars()) }
    }
}

@Composable
private fun TopScrim(item: ViewerItem, onBack: () -> Unit, modifier: Modifier) {
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val pattern = if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm a"
    val words = DateWords(
        stringResource(R.string.viewer_today),
        stringResource(R.string.viewer_yesterday),
        locale,
        DateTimeFormatter.ofPattern(pattern, locale)
    )
    val date = viewerDate(item.timeMs, LocalDate.now(), ZoneId.systemDefault(), words)
    Row(
        modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = SCRIM_ALPHA), Color.Transparent)))
            .statusBarsPadding()
            .padding(horizontal = 4.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(ZapIcons.ArrowBack.painter(), stringResource(R.string.viewer_back), tint = Color.White)
        }
        Spacer(Modifier.width(8.dp))
        Column {
            Text(item.sender, color = Color.White, style = MaterialTheme.typography.titleMedium, maxLines = 1)
            Text(date, color = Color.White.copy(alpha = DIM_ALPHA), style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun Caption(text: String, modifier: Modifier) {
    Text(
        text,
        color = Color.White,
        style = MaterialTheme.typography.bodyLarge,
        maxLines = CAPTION_LINES,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = SCRIM_ALPHA))))
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 20.dp)
    )
}

@Composable
private fun NotDownloaded(item: ViewerItem, download: DownloadState?, onDownload: () -> Unit) {
    val badge = when {
        download is DownloadState.Running -> MediaBadge.Progress(download.percent?.let { it / PERCENT }, cancel = false)

        download is DownloadState.Failed && download.failure == DownloadFailure.Unavailable ->
            MediaBadge.Unavailable(stringResource(R.string.media_unavailable))

        download is DownloadState.Failed -> MediaBadge.Retry(stringResource(R.string.media_retry))

        else -> MediaBadge.Download(null)
    }
    Box(
        Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { onDownload() } },
        contentAlignment = Alignment.Center
    ) {
        BlurredPreview(item.preview?.bytes, icon = null, modifier = Modifier.fillMaxSize())
        MediaStateBadge(badge)
    }
}

/** A photo, zoomed by pinch (1â€“4Ã—) or double tap (2.5Ã—), panned within its edges (plan 019, `Zoomable`). */
@Composable
private fun PhotoPage(item: ViewerItem, onZoom: (Boolean) -> Unit, onTap: () -> Unit, onOpenWith: () -> Unit) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }
    var broken by remember { mutableStateOf(false) }
    val latestZoom by rememberUpdatedState(onZoom)
    fun set(next: Float) {
        scale = next.coerceIn(1f, MAX_ZOOM)
        if (scale == 1f) {
            offsetX = 0f
            offsetY = 0f
        }
        latestZoom(scale > 1f)
    }
    if (broken) {
        Column(
            Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(stringResource(R.string.viewer_cant_show), color = Color.White)
            TextButton(onClick = onOpenWith) { Text(stringResource(R.string.viewer_open_with)) }
        }
        return
    }
    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures(onTap = { onTap() }, onDoubleTap = { set(if (scale > 1f) 1f else DOUBLE_TAP_ZOOM) })
            }
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, _ ->
                    set(scale * zoom)
                    val maxX = size.width * (scale - 1) / 2
                    val maxY = size.height * (scale - 1) / 2
                    offsetX = (offsetX + pan.x).coerceIn(-maxX, maxX)
                    offsetY = (offsetY + pan.y).coerceIn(-maxY, maxY)
                }
            }
    ) {
        AsyncImage(
            model = File(item.path.orEmpty()),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            onError = { broken = true },
            modifier = Modifier
                .fillMaxSize()
                .sharedMedia("media-${item.id}")
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offsetX
                    translationY = offsetY
                }
        )
    }
}

/** A GIF, looped without sound; under reduced motion it plays once and a tap plays it again. */
@OptIn(UnstableApi::class)
@Composable
private fun GifPage(id: String, path: String, onTap: () -> Unit) {
    val context = LocalContext.current
    val reduce = ZapTheme.state.reduceMotion
    val player = remember(path) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(File(path).toURI().toString()))
            volume = 0f
            prepare()
            playWhenReady = true
        }
    }
    LaunchedEffect(reduce) { player.repeatMode = if (reduce) Player.REPEAT_MODE_OFF else Player.REPEAT_MODE_ONE }
    DisposableEffect(player) { onDispose { player.release() } }
    Box(
        Modifier.fillMaxSize().pointerInput(reduce) {
            detectTapGestures {
                if (reduce && player.playbackState == Player.STATE_ENDED) {
                    player.seekTo(0)
                    player.play()
                } else {
                    onTap()
                }
            }
        }
    ) {
        PlayerSurface(player = player, modifier = Modifier.fillMaxSize().sharedMedia("media-$id"))
    }
}

private const val SCRIM_ALPHA = 0.6f
private const val DIM_ALPHA = 0.8f
private const val CAPTION_LINES = 3
