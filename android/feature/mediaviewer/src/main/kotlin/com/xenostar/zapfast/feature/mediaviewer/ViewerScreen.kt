package com.xenostar.zapfast.feature.mediaviewer

import android.text.format.DateFormat
import android.text.format.Formatter
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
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
import com.xenostar.zapfast.core.designsystem.component.Choice
import com.xenostar.zapfast.core.designsystem.component.ChoiceDialog
import com.xenostar.zapfast.core.designsystem.component.MediaBadge
import com.xenostar.zapfast.core.designsystem.component.MediaStateBadge
import com.xenostar.zapfast.core.designsystem.component.WindowVisibleEffect
import com.xenostar.zapfast.core.designsystem.component.sharedMedia
import com.xenostar.zapfast.core.designsystem.expressive.DIMMED_ALPHA
import com.xenostar.zapfast.core.designsystem.expressive.ZapButton
import com.xenostar.zapfast.core.designsystem.expressive.ZapButtonStyle
import com.xenostar.zapfast.core.designsystem.expressive.ZapIconButton
import com.xenostar.zapfast.core.designsystem.generated.ZapIcons
import com.xenostar.zapfast.core.designsystem.haptics.ZapHaptic
import com.xenostar.zapfast.core.designsystem.haptics.rememberZapHaptics
import com.xenostar.zapfast.core.designsystem.motion.zapSpatial
import com.xenostar.zapfast.core.designsystem.theme.OnBlackColors
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme
import com.xenostar.zapfast.core.model.DownloadFailure
import com.xenostar.zapfast.core.model.DownloadState
import com.xenostar.zapfast.core.model.ForwardRequest
import com.xenostar.zapfast.core.model.MediaKind
import com.xenostar.zapfast.core.model.ViewerRequest
import java.io.File
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.launch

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
    val playPause: Flow<Unit> = emptyFlow(),
    /** The sound of a video, by its message: the route's own (change 029). */
    val sound: (String) -> VideoSound = { VideoSound() },
    /** Whether the viewer shows and hides the system bars; the sample host keeps them hidden (change 023). */
    val ownsSystemBars: Boolean = true
)

/** The full-screen viewer for [request] (spec 019, "Viewer"), with its view model. */
@Composable
fun MediaViewerRoute(
    request: ViewerRequest,
    onBack: () -> Unit,
    hooks: ViewerHooks = ViewerHooks(),
    onForward: (ForwardRequest) -> Unit = {}
) {
    val viewModel =
        hiltViewModel<ViewerViewModel, ViewerViewModel.Factory>(key = request.toKey()) { it.create(request) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val latestBack by rememberUpdatedState(onBack)
    val latestForward by rememberUpdatedState(onForward)
    LaunchedEffect(state.closed) { if (state.closed) latestBack() }
    WindowVisibleEffect(viewModel::visible)
    val snackbars = remember { SnackbarHostState() }
    val resources = LocalResources.current
    val haptics by rememberUpdatedState(rememberZapHaptics())
    LaunchedEffect(viewModel) {
        launch { viewModel.forwarding.collect { latestForward(it) } }
        // A new one takes the place of the one on screen; only what did not work is felt.
        val failures = viewModel.notices.map { resources.getString(it) to true }
        val forwards = viewModel.forwarded.map { failed ->
            when (failed) {
                0 -> resources.getString(R.string.viewer_forwarded) to false
                else -> resources.getQuantityString(R.plurals.viewer_forward_failed, failed, failed) to true
            }
        }
        val saved = viewModel.saved.map { folder -> resources.getString(R.string.viewer_saved, folder) to false }
        merge(failures, forwards, saved).collectLatest { (words, failure) ->
            if (failure) haptics(ZapHaptic.Reject)
            snackbars.showSnackbar(words)
        }
    }
    ViewerScreen(
        state = state,
        startMs = request.startMs,
        onBack = onBack,
        onDownload = viewModel::download,
        onOpenWith = { viewModel.openWith(it) },
        onPage = viewModel::pageShown,
        openedId = request.messageId,
        hooks = ViewerHooks(
            hooks.pipActive,
            hooks.onPip,
            hooks.onEnterPip,
            hooks.playPause,
            { id -> VideoSound({ on -> viewModel.onSounding(id, on) }, viewModel.quiet) },
            hooks.ownsSystemBars
        ),
        actions =
            ViewerActions(
                onReply = {
                    viewModel.reply(it)
                    onBack()
                },
                onStar = viewModel::star,
                onForward = viewModel::forward,
                onShare = viewModel::share,
                onSave = viewModel::save,
                onDelete = viewModel::askDelete,
                onDeleteForMe = viewModel::deleteForMe,
                onDeleteForEveryone = viewModel::deleteForEveryone,
                onKeep = viewModel::keep
            ),
        snackbars = snackbars
    )
}

private fun ViewerRequest.toKey() = "viewer:${chat.value}:$messageId"

/**
 * The viewer's content (spec 019): black, the album's items in a pager, oldest first, and the bars a tap shows or
 * hides: the top scrim, the caption and the strip. [openedId] is the item opened, which starts at [startMs].
 */
@Suppress("LongParameterList", "LongMethod", "CyclomaticComplexMethod")
@Composable
fun ViewerScreen(
    state: ViewerUiState,
    startMs: Long,
    onBack: () -> Unit,
    onDownload: (String) -> Unit,
    onOpenWith: (ViewerItem) -> Unit,
    modifier: Modifier = Modifier,
    onPage: (String) -> Unit = {},
    openedId: String? = state.current,
    hooks: ViewerHooks = ViewerHooks(),
    actions: ViewerActions = ViewerActions(),
    snackbars: SnackbarHostState = remember { SnackbarHostState() }
) {
    val items = state.items
    val pager = rememberPagerState(items.indexOfFirst { it.id == state.current }.coerceAtLeast(0)) { items.size }
    val item = items.getOrNull(pager.currentPage)
    var bars by remember { mutableStateOf(true) }
    var dragY by remember { mutableFloatStateOf(0f) }
    var zoomed by remember { mutableStateOf(false) }
    // The item the pager rests on, by id: items added before it move its index.
    var restingOn by remember { mutableStateOf(state.current) }
    // Kept while another screen is over the viewer (change 022): the opened video starts by itself once.
    var started by rememberSaveable(openedId) { mutableStateOf(false) }
    var sheet by remember { mutableStateOf<String?>(null) }
    // The caption and strip's height, so the player's controls sit above them (hands-on run, change 019).
    var barsHeight by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    val closeAt = with(LocalDensity.current) { CloseDistance.toPx() }
    val scope = rememberCoroutineScope()
    val reduce = ZapTheme.state.reduceMotion
    val paging = zapSpatial<Float>()
    val latestPage by rememberUpdatedState(onPage)
    val latestClose by rememberUpdatedState(onBack)
    FollowItem(pager, state) { id ->
        restingOn = id
        latestPage(id)
    }
    LaunchedEffect(pager.currentPage) { zoomed = false }
    PipOnlyForVideos(items.firstOrNull { it.id == restingOn }, hooks.onPip)
    if (hooks.ownsSystemBars) SystemBars(visible = bars && !hooks.pipActive)
    OnBlackColors {
        Box(
            modifier
                .fillMaxSize()
                .background(Color.Black)
                .pointerInput(zoomed) {
                    if (zoomed) return@pointerInput
                    detectVerticalDragGestures(
                        onDragEnd = { if (dragY > closeAt) latestClose() else dragY = 0f },
                        onDragCancel = { dragY = 0f }
                    ) { _, amount -> dragY = (dragY + amount).coerceAtLeast(0f) }
                }
        ) {
            HorizontalPager(
                state = pager,
                key = { items[it].id },
                modifier = Modifier.fillMaxSize().offset { IntOffset(0, dragY.roundToInt()) }
            ) { page ->
                val shown = items[page]
                ItemPage(
                    shown,
                    state.downloads[shown.id],
                    startMs.takeIf { shown.id == openedId && !started },
                    bars,
                    onBars = { bars = it },
                    onZoom = { zoomed = it },
                    onDownload = { onDownload(shown.id) },
                    onOpenWith = { onOpenWith(shown) },
                    hooks = PlayerHooks(
                        onPip = hooks.onPip,
                        onCantPlay = { onOpenWith(shown) },
                        onCaption = { sheet = shown.id },
                        onStarted = { if (shown.id == openedId) started = true },
                        playPause = hooks.playPause,
                        sound = hooks.sound(shown.id)
                    ),
                    pipActive = hooks.pipActive,
                    active = shown.id == restingOn,
                    above = with(density) { barsHeight.toDp() }
                )
            }
            if (bars && !hooks.pipActive && item != null) {
                TopScrim(
                    item,
                    onBack,
                    Modifier.align(Alignment.TopCenter),
                    // Picture-in-picture sits in the top bar while a downloaded video shows (DESIGN §11).
                    onPip = hooks.onEnterPip,
                    state = state,
                    actions = actions
                )
                BottomBars(
                    item,
                    items,
                    pager.currentPage,
                    Modifier.align(Alignment.BottomCenter).onSizeChanged { barsHeight = it.height },
                    onCaption = { sheet = item.id },
                    toolbar = { ViewerToolbar(item, state, actions) }
                ) { index ->
                    scope.launch {
                        if (reduce) {
                            pager.scrollToPage(index)
                        } else {
                            pager.animateScrollToPage(index, animationSpec = paging)
                        }
                    }
                }
            }
            SnackbarHost(
                snackbars,
                Modifier.align(Alignment.BottomCenter).padding(bottom = with(density) { barsHeight.toDp() })
            )
        }
    }
    state.deleting?.let { DeleteQuestion(it, actions) }
    // A normal light or dark sheet, so outside the colours for black.
    items.firstOrNull { it.id == sheet }?.caption?.let { CaptionSheet(it) { sheet = null } }
}

/** One page: its download state, the player, the GIF or the zoomable photo; [startMs] only for the opened item. */
@Suppress("LongParameterList")
@Composable
private fun ItemPage(
    item: ViewerItem,
    download: DownloadState?,
    startMs: Long?,
    bars: Boolean,
    onBars: (Boolean) -> Unit,
    onZoom: (Boolean) -> Unit,
    onDownload: () -> Unit,
    onOpenWith: () -> Unit,
    hooks: PlayerHooks,
    pipActive: Boolean,
    active: Boolean,
    above: Dp
) {
    val path = item.path
    when {
        path == null -> NotDownloaded(item, download, onDownload)

        item.kind == MediaKind.Video ->
            PlayerPage(
                path = path,
                opened = startMs != null,
                startMs = startMs ?: 0L,
                controls = bars,
                onControls = onBars,
                hooks = hooks,
                pipActive = pipActive,
                active = active,
                caption = item.caption,
                above = above
            )

        item.kind == MediaKind.Gif -> GifPage(item.id, path) { onBars(!bars) }

        else -> PhotoPage(item, onZoom = onZoom, onTap = { onBars(!bars) }, onOpenWith = onOpenWith)
    }
}

@Composable
private fun TopScrim(
    item: ViewerItem,
    onBack: () -> Unit,
    modifier: Modifier,
    onPip: () -> Unit,
    state: ViewerUiState,
    actions: ViewerActions
) {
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
        ZapIconButton(ZapIcons.ArrowBack, stringResource(R.string.viewer_back), onBack, tint = Color.White)
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(item.sender, color = Color.White, style = MaterialTheme.typography.titleMedium, maxLines = 1)
            Text(date, color = Color.White.copy(alpha = DIM_ALPHA), style = MaterialTheme.typography.bodySmall)
        }
        if (item.kind == MediaKind.Video && item.path != null) {
            ZapIconButton(ZapIcons.PictureInPictureAlt, stringResource(R.string.player_pip), onPip, tint = Color.White)
        }
        when {
            !item.settled -> Unit

            item.kind == MediaKind.Video -> VideoMenu(item, state, actions)

            else -> ZapIconButton(
                ZapIcons.Star,
                stringResource(if (item.starred) R.string.viewer_unstar else R.string.viewer_star),
                { actions.onStar(item) },
                tint = if (state.online) Color.White else Color.White.copy(alpha = DIMMED_ALPHA),
                filledIcon = item.starred
            )
        }
    }
}

@Composable
private fun DeleteQuestion(everyone: Boolean, actions: ViewerActions) = ChoiceDialog(
    stringResource(R.string.viewer_delete_question),
    buildList {
        if (everyone) add(Choice(stringResource(R.string.viewer_delete_everyone), actions.onDeleteForEveryone))
        add(Choice(stringResource(R.string.viewer_delete_me), actions.onDeleteForMe))
        add(Choice(stringResource(R.string.viewer_delete_cancel), actions.onKeep))
    },
    actions.onKeep
)

@Composable
private fun NotDownloaded(item: ViewerItem, download: DownloadState?, onDownload: () -> Unit) {
    val badge = when {
        download is DownloadState.Running -> MediaBadge.Progress(download.percent?.let { it / PERCENT }, cancel = true)

        download is DownloadState.Failed && download.failure == DownloadFailure.Unavailable ->
            MediaBadge.Unavailable(stringResource(R.string.media_unavailable))

        download is DownloadState.Failed -> MediaBadge.Retry(stringResource(R.string.media_retry))

        else -> MediaBadge.Download(
            item.sizeBytes.takeIf { it > 0 }?.let { Formatter.formatShortFileSize(LocalContext.current, it) }
        )
    }
    val latestDownload by rememberUpdatedState(onDownload)
    Box(
        Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { latestDownload() } },
        contentAlignment = Alignment.Center
    ) {
        BlurredPreview(item.preview?.bytes, icon = null, modifier = Modifier.fillMaxSize())
        MediaStateBadge(badge)
    }
}

/** A photo, zoomed by pinch (1–4×) or double tap (2.5×), panned within its edges (plan 019, `Zoomable`). */
@Composable
private fun PhotoPage(item: ViewerItem, onZoom: (Boolean) -> Unit, onTap: () -> Unit, onOpenWith: () -> Unit) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }
    var broken by remember { mutableStateOf(false) }
    var box by remember { mutableStateOf(IntSize.Zero) }
    val latestZoom by rememberUpdatedState(onZoom)
    val latestTap by rememberUpdatedState(onTap)
    fun set(next: Float) {
        scale = next.coerceIn(1f, MAX_ZOOM)
        if (scale == 1f) {
            offsetX = 0f
            offsetY = 0f
        }
        latestZoom(scale > 1f)
    }
    val transform = rememberTransformableState { zoom, pan, _ ->
        set(scale * zoom)
        val maxX = box.width * (scale - 1) / 2
        val maxY = box.height * (scale - 1) / 2
        offsetX = (offsetX + pan.x).coerceIn(-maxX, maxX)
        offsetY = (offsetY + pan.y).coerceIn(-maxY, maxY)
    }
    if (broken) {
        Column(
            Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(stringResource(R.string.viewer_cant_show), color = Color.White)
            ZapButton(onOpenWith, style = ZapButtonStyle.Text) { Text(stringResource(R.string.viewer_open_with)) }
        }
        return
    }
    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { latestTap() },
                    onDoubleTap = { set(if (scale > 1f) 1f else DOUBLE_TAP_ZOOM) }
                )
            }
            .onSizeChanged { box = it }
            // A one-finger drag pans only while zoomed and away from the edge it moves to; otherwise the pager
            // takes it to the next item.
            .transformable(transform, canPan = { pan ->
                val maxX = box.width * (scale - 1) / 2
                val atEdge = (pan.x > 0 && offsetX >= maxX) || (pan.x < 0 && offsetX <= -maxX)
                scale > 1f && !(atEdge && abs(pan.x) > abs(pan.y))
            })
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
    val latestTap by rememberUpdatedState(onTap)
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
                    latestTap()
                }
            }
        }
    ) {
        PlayerSurface(player = player, modifier = Modifier.fillMaxSize().sharedMedia("media-$id"))
    }
}

internal const val SCRIM_ALPHA = 0.6f
private const val DIM_ALPHA = 0.8f
