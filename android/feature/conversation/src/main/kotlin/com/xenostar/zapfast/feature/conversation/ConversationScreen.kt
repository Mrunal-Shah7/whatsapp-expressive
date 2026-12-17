package com.xenostar.zapfast.feature.conversation

import android.app.KeyguardManager
import android.content.Context
import android.text.format.DateFormat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.currentStateAsState
import com.xenostar.zapfast.core.designsystem.component.DatePill
import com.xenostar.zapfast.core.designsystem.component.DoodleBackground
import com.xenostar.zapfast.core.designsystem.component.HistoryRow
import com.xenostar.zapfast.core.designsystem.component.ShapeAvatar
import com.xenostar.zapfast.core.designsystem.component.SystemChip
import com.xenostar.zapfast.core.designsystem.component.TypingBubble
import com.xenostar.zapfast.core.designsystem.component.UnreadDivider
import com.xenostar.zapfast.core.designsystem.component.WindowVisibleEffect
import com.xenostar.zapfast.core.designsystem.component.sharedAvatar
import com.xenostar.zapfast.core.designsystem.generated.ZapIcons
import com.xenostar.zapfast.core.designsystem.icons.painter
import com.xenostar.zapfast.core.designsystem.motion.zapEffects
import com.xenostar.zapfast.core.designsystem.motion.zapSpatial
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme
import com.xenostar.zapfast.core.model.MediaKind
import com.xenostar.zapfast.core.model.MessageContent
import com.xenostar.zapfast.core.model.Receipt
import com.xenostar.zapfast.core.model.ViewerRequest
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch

/** Items from the top of the list within which the next older page is asked for (plan 016). */
private const val PAGE_AHEAD = 20

/** The jump button animates when the newest message is at most this many screens away. */
private const val ANIMATED_SCREENS = 3

/** Where the divider sits when the chat opens at it: a quarter of the list from its top. */
private const val DIVIDER_FROM_BOTTOM = 0.75f

private val AvatarSize = 40.dp
private val SenderAvatarSize = 32.dp
private val BarRadius = 28.dp

/** The pinned date pill's distance from the list's top, and the inline pill's padding above and below it. */
private val PillInset = 8.dp

/** The space the pinned pill keeps above the next day's pill as that one pushes it out (TR-046). */
private val PillGap = 8.dp

/** The pinned pill's day, and the top of the next newer day's pill item from the list's top (px), when on screen. */
private data class PinnedDay(val date: LocalDate, val nextTop: Int?)

/**
 * A conversation (spec 016) with its view model. [onTop] says whether it is the shell's top entry; [onBack] leaves;
 * [onOpenViewer] opens a photo, video or GIF full screen (change 019).
 */
@Composable
fun ConversationRoute(chatId: String, onTop: Boolean, onBack: () -> Unit, onOpenViewer: (ViewerRequest) -> Unit = {}) {
    val viewModel =
        hiltViewModel<ConversationViewModel, ConversationViewModel.Factory>(key = chatId) { it.create(chatId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val composer by viewModel.composerUi.collectAsStateWithLifecycle()
    val media by viewModel.media.collectAsStateWithLifecycle()
    val latestViewer by rememberUpdatedState(onOpenViewer)
    val context = LocalContext.current
    val resources = LocalResources.current
    val reduceMotion = ZapTheme.state.reduceMotion
    val listState = rememberLazyListState()
    val snackbars = remember { SnackbarHostState() }
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val uri = LocalUriHandler.current
    LaunchedEffect(viewModel) {
        launch { viewModel.snackbars.collect { snackbars.showSnackbar(resources.getString(it)) } }
        launch {
            viewModel.scrollToBottom.collect {
                if (reduceMotion) listState.scrollToItem(0) else listState.animateScrollToItem(0)
            }
        }
        launch {
            viewModel.focus.collect {
                runCatching { focus.requestFocus() }
                keyboard?.show()
            }
        }
        launch {
            viewModel.mediaEffects.collect { effect ->
                when (effect) {
                    is MediaEffect.OpenViewer -> latestViewer(effect.request)
                    is MediaEffect.Notice -> snackbars.showSnackbar(resources.getString(noticeText(effect.kind)))
                }
            }
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        viewModel.leaveComposer()
        viewModel.onPausePlayback()
    }
    DisposableEffect(viewModel) { onDispose { viewModel.leaveComposer() } }
    var is24Hour by remember { mutableStateOf(DateFormat.is24HourFormat(context)) }
    LifecycleResumeEffect(viewModel) {
        is24Hour = DateFormat.is24HourFormat(context)
        onPauseOrDispose {}
    }
    LaunchedEffect(onTop) { viewModel.onTop(onTop) }
    WindowVisibleEffect(viewModel::visible)
    ConversationScreen(
        state = state,
        chatId = chatId,
        is24Hour = is24Hour,
        onBack = onBack,
        onTopReached = viewModel::onTopReached,
        onTryAgain = viewModel::onTryAgain,
        onJump = viewModel::onJump,
        onScrolledAway = viewModel::onScrolledAway,
        onAtBottom = viewModel::onAtBottom,
        listState = listState,
        composer = composer,
        composerCallbacks =
            ComposerCallbacks(
                onValueChange = viewModel::onValueChange,
                onSend = viewModel::onSend,
                onSave = viewModel::onSave,
                onCancel = viewModel::onCancel,
                onClosePreview = viewModel::onClosePreview
            ),
        bubbleActions =
            BubbleActions(
                onReply = viewModel::onReply,
                onEdit = viewModel::onEdit,
                canEdit = viewModel::canEdit,
                onRetry = viewModel::onRetry,
                onOpenLink = { runCatching { uri.openUri(it) } },
                onMediaTap = viewModel::onMediaTap,
                onFullScreen = viewModel::onFullScreen,
                onUndecodable = viewModel::onUndecodable
            ),
        snackbars = snackbars,
        fieldModifier = Modifier.focusRequester(focus),
        media = media,
        onSettled = viewModel::onSettled,
        onPausePlayback = viewModel::onPausePlayback
    )
}

private fun noticeText(kind: NoticeKind): Int = when (kind) {
    NoticeKind.NoApp -> R.string.media_no_app
    NoticeKind.OpenOnPhone -> R.string.media_open_on_phone
    NoticeKind.NotConnected -> R.string.media_not_connected
    NoticeKind.StorageFull -> R.string.media_storage_full
}

/** The conversation (spec 016): the top bar, the messages over the doodle background, the jump button, the composer. */
// One screen's layout; its parts are separate composables below.
@Suppress("LongParameterList")
@Composable
fun ConversationScreen(
    state: ConversationUiState,
    chatId: String,
    is24Hour: Boolean,
    onBack: () -> Unit,
    onTopReached: () -> Unit,
    onTryAgain: () -> Unit,
    onJump: () -> Unit,
    onScrolledAway: () -> Unit,
    onAtBottom: () -> Unit,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
    zone: ZoneId = ZoneId.systemDefault(),
    clock: Clock = Clock.systemDefaultZone(),
    composer: ComposerUi = ComposerUi(),
    composerCallbacks: ComposerCallbacks = ComposerCallbacks(),
    bubbleActions: BubbleActions = BubbleActions(),
    snackbars: SnackbarHostState = remember { SnackbarHostState() },
    fieldModifier: Modifier = Modifier,
    media: MediaUi = MediaUi(),
    onSettled: (List<String>) -> Unit = {},
    onPausePlayback: () -> Unit = {}
) {
    val context = LocalContext.current
    val latestPause by rememberUpdatedState(onPausePlayback)
    val players = remember { InlinePlayers(context) { latestPause() } }
    DisposableEffect(players) { onDispose { players.release() } }
    CompositionLocalProvider(LocalConvMedia provides ConvMedia(media, players)) {
        val locale = LocalConfiguration.current.locales[0]
        val today = stringResource(R.string.conv_today)
        val yesterday = stringResource(R.string.conv_yesterday)
        val formats = remember(locale, is24Hour, today, yesterday) { ConvFormats(locale, is24Hour, today, yesterday) }
        val now = remember(state.items) { Instant.now(clock) }
        DoodleBackground(enabled = true, offsetY = { 0f }, modifier = modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize()) {
                TopBar(state, chatId, formats, now.toEpochMilli(), zone, onBack)
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    MessageList(
                        state,
                        formats,
                        zone,
                        now,
                        listState,
                        onTopReached,
                        onTryAgain,
                        onScrolledAway,
                        onAtBottom,
                        bubbleActions
                    )
                    InlinePlayback(state.items, listState, players, onSettled, onPausePlayback)
                    JumpButton(state, listState, onJump, Modifier.align(Alignment.BottomEnd).padding(16.dp))
                    SnackbarHost(snackbars, Modifier.align(Alignment.BottomCenter))
                }
                ConversationComposer(composer, composerCallbacks, fieldModifier = fieldModifier)
            }
        }
    }
}

/**
 * Which bubbles are on screen once scrolling stops (for automatic downloads), and what the inline players play: the
 * tapped video while it stays on screen, then the downloaded GIFs on screen, none while stopped or under reduced motion
 * (plan 019, "Inline players").
 */
@Composable
private fun InlinePlayback(
    items: List<ConvItem>,
    listState: LazyListState,
    players: InlinePlayers,
    onSettled: (List<String>) -> Unit,
    onPausePlayback: () -> Unit
) {
    val media = LocalConvMedia.current.ui
    val reduce = ZapTheme.state.reduceMotion
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val started = lifecycle.isAtLeast(Lifecycle.State.STARTED)
    val latestSettled by rememberUpdatedState(onSettled)
    val visible by remember {
        derivedStateOf {
            listState.layoutInfo.visibleItemsInfo.mapNotNull { (it.key as? String)?.removePrefix(MESSAGE_KEY) }
        }
    }
    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress to visible }
            .distinctUntilChanged()
            .filter { !it.first }
            .collect { latestSettled(it.second) }
    }
    LaunchedEffect(visible, media.playing, media.undecodable, items, started, reduce) {
        val playing = media.playing
        if (playing != null && (playing !in visible || !started)) onPausePlayback()
        val byId = items.filterIsInstance<ConvItem.Bubble>().associateBy { it.message.id }
        fun pathOf(id: String, kind: MediaKind): String? =
            (byId[id]?.message?.content as? MessageContent.Media)?.takeIf { it.kind == kind }?.attachment?.path
        val video = playing?.takeIf { it in visible && started }?.let { id ->
            pathOf(id, MediaKind.Video)?.let {
                id to
                    it
            }
        }
        val gifs =
            if (!started || reduce) {
                emptyList()
            } else {
                visible.filter {
                    it !in media.undecodable
                }.mapNotNull { id -> pathOf(id, MediaKind.Gif)?.let { id to it } }
            }
        players.update(InlineWants(video, gifs))
    }
}

private const val MESSAGE_KEY = "m:"

@Composable
@Suppress("LongParameterList")
private fun TopBar(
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
            .clip(RoundedCornerShape(bottomStart = BarRadius, bottomEnd = BarRadius))
            .background(colors.surfaceContainer)
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(horizontal = 4.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(ZapIcons.ArrowBack.painter(), stringResource(R.string.conv_back), tint = colors.onSurface)
        }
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

// The list's behaviour (opening, paging, following, the sticky pill) reads one state; split, it would pass it around.
@Suppress("LongParameterList", "LongMethod", "CyclomaticComplexMethod")
@Composable
private fun MessageList(
    state: ConversationUiState,
    formats: ConvFormats,
    zone: ZoneId,
    now: Instant,
    listState: LazyListState,
    onTopReached: () -> Unit,
    onTryAgain: () -> Unit,
    onScrolledAway: () -> Unit,
    onAtBottom: () -> Unit,
    actions: BubbleActions
) {
    val items = state.items
    val latestItems by rememberUpdatedState(items)
    val reduce = ZapTheme.state.reduceMotion
    val today = now.atZone(zone).toLocalDate()

    // Opening position, once (plan 016, "Screen").
    var opened by remember { mutableStateOf(false) }
    LaunchedEffect(state.openAt) {
        val openAt = state.openAt ?: return@LaunchedEffect
        if (opened) return@LaunchedEffect
        opened = true
        val index = (openAt as? OpenAt.Divider)?.let { latestItems.indexOfFirst { it is ConvItem.Divider } } ?: -1
        val onScreen = listState.layoutInfo.visibleItemsInfo.size
        if (index > 0 && index >= onScreen) {
            val viewport = listState.layoutInfo.viewportSize.height
            listState.scrollToItem(index, -(viewport * DIVIDER_FROM_BOTTOM).toInt())
        } else {
            listState.scrollToItem(0)
        }
    }

    // Paging: near the top asks for older messages, again each time the list grows while near it.
    LaunchedEffect(listState) {
        snapshotFlow {
            val last = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
            val size = latestItems.size
            (last >= size - PAGE_AHEAD) to size
        }.distinctUntilChanged().filter { it.first }.collect { onTopReached() }
    }

    // Away from the newest message, and back at it.
    LaunchedEffect(listState) {
        snapshotFlow { listState.firstVisibleItemIndex > listState.layoutInfo.visibleItemsInfo.size.coerceAtLeast(1) }
            .distinctUntilChanged()
            .collect { away -> if (away) onScrolledAway() }
    }
    LaunchedEffect(listState) {
        snapshotFlow { listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0 }
            .distinctUntilChanged()
            .collect { atBottom -> if (atBottom) onAtBottom() }
    }

    // Following: a new newest item is shown when the owner was at the newest one, and always for the owner's own
    // message (change 018). The list keeps its first visible item by key, so after an arrival that item sits at the
    // old newest's index: one more for the message, two when a day's first message brings its date pill.
    val newestKey = items.firstOrNull()?.key
    val newestIsOwn = (items.firstOrNull() as? ConvItem.Bubble)?.message?.fromMe == true
    var previousNewest by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(newestKey) {
        val before = previousNewest
        previousNewest = newestKey
        if (before == null || before == newestKey) return@LaunchedEffect
        val beforeIndex = items.indexOfFirst { it.key == before }.takeIf { it >= 0 } ?: 1
        if (newestIsOwn || listState.firstVisibleItemIndex <= beforeIndex) {
            if (reduce) listState.scrollToItem(0) else listState.animateScrollToItem(0)
        }
    }

    val words = bubbleWords()
    LazyColumn(
        Modifier.fillMaxSize().testTag(LIST_TAG),
        state = listState,
        reverseLayout = true,
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
    ) {
        items(items, key = { it.key }, contentType = { it::class }) { item ->
            val animated =
                if (reduce) {
                    Modifier.animateItem(fadeInSpec = zapEffects(), placementSpec = null, fadeOutSpec = zapEffects())
                } else {
                    Modifier.animateItem(
                        fadeInSpec = zapEffects(),
                        placementSpec = zapSpatial(),
                        fadeOutSpec = zapEffects()
                    )
                }
            ListItem(item, formats, zone, today, words, onTryAgain, animated, actions)
        }
    }

    // The pinned date pill of the day at the top of the screen. The next newer day's pill pushes it out as it
    // reaches it, as a sticky header would; drawn over it, the two overlapped (TR-046).
    val pinned by remember {
        androidx.compose.runtime.derivedStateOf {
            val info = listState.layoutInfo
            val visible = info.visibleItemsInfo
            val top = visible.lastOrNull()?.index ?: return@derivedStateOf null
            val shown = latestItems
            val dayIndex =
                (top until shown.size).firstOrNull { shown[it] is ConvItem.Day } ?: return@derivedStateOf null
            val dayVisible = visible.any { it.index == dayIndex }
            val allShown = listState.firstVisibleItemIndex == 0 && visible.size >= shown.size
            if (dayVisible || allShown) return@derivedStateOf null
            // The list is reversed: offsets count up from its bottom, so an item's top is measured down from the end.
            val next =
                visible.filter { it.index < dayIndex && shown.getOrNull(it.index) is ConvItem.Day }
                    .maxByOrNull { it.index }
            PinnedDay(
                (shown[dayIndex] as ConvItem.Day).date,
                next?.let {
                    info.viewportEndOffset - it.offset - it.size
                }
            )
        }
    }
    var pillHeight by remember { mutableIntStateOf(0) }
    pinned?.let { day ->
        Box(Modifier.fillMaxWidth().clipToBounds(), contentAlignment = Alignment.TopCenter) {
            DatePill(
                formats.day(day.date, today),
                Modifier
                    .padding(top = PillInset)
                    .onSizeChanged { pillHeight = it.height }
                    .offset { IntOffset(0, pushUp(day.nextTop, pillHeight)) }
            )
        }
    }
}

/**
 * How far (px, zero or less) the pinned pill moves up so the next day's pill, whose item starts [nextTop] px from the
 * list's top, keeps [PillGap] below it. The pinned pill sits [PillInset] from the top; the inline one [PillInset]
 * inside its item.
 */
private fun Density.pushUp(nextTop: Int?, pillHeight: Int): Int {
    if (nextTop == null) return 0
    val pinnedBottom = PillInset.roundToPx() + pillHeight
    val inlineTop = nextTop + PillInset.roundToPx()
    return (inlineTop - PillGap.roundToPx() - pinnedBottom).coerceAtMost(0)
}

@Composable
private fun bubbleWords(): BubbleWords {
    val edited = stringResource(R.string.conv_edited)
    val forwarded = stringResource(R.string.conv_forwarded)
    val deletedIn = stringResource(R.string.conv_deleted_in)
    val deletedOut = stringResource(R.string.conv_deleted_out)
    val onPhone = stringResource(R.string.conv_open_on_phone)
    val replyTo = stringResource(R.string.conv_reply_to)
    val mediaNames = MediaKind.entries.associateWith { mediaName(it) }
    val waiting = stringResource(R.string.conv_waiting)
    val retryHint = stringResource(R.string.conv_retry_hint)
    val notDownloaded = stringResource(R.string.media_not_downloaded)
    val states = mapOf(
        Receipt.Pending to stringResource(R.string.conv_state_pending),
        Receipt.Sent to stringResource(R.string.conv_state_sent),
        Receipt.Delivered to stringResource(R.string.conv_state_delivered),
        Receipt.Read to stringResource(R.string.conv_state_read),
        Receipt.Failed to stringResource(R.string.conv_state_failed)
    )
    return remember(edited, forwarded, replyTo, states, waiting, retryHint, notDownloaded, mediaNames) {
        BubbleWords(
            edited,
            forwarded,
            deletedIn,
            deletedOut,
            onPhone,
            { replyTo.format(it) },
            { states[it] },
            waiting,
            retryHint,
            notDownloaded
        ) { mediaNames.getValue(it) }
    }
}

// One branch per kind of row.
@Suppress("LongParameterList", "CyclomaticComplexMethod")
@Composable
private fun ListItem(
    item: ConvItem,
    formats: ConvFormats,
    zone: ZoneId,
    today: LocalDate,
    words: BubbleWords,
    onTryAgain: () -> Unit,
    modifier: Modifier,
    actions: BubbleActions
) {
    when (item) {
        is ConvItem.Bubble -> {
            val time = formats.time(item.message.timeMs, zone)
            val description = remember(item, time, words) { bubbleDescription(item, time, words) }
            val gap = if (item.position == com.xenostar.zapfast.core.designsystem.shape.BubblePosition.Single ||
                item.position == com.xenostar.zapfast.core.designsystem.shape.BubblePosition.First
            ) {
                8.dp
            } else {
                3.dp
            }
            Row(
                modifier.fillMaxWidth().padding(top = gap),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                if (item.indent) {
                    Box(Modifier.size(SenderAvatarSize)) {
                        item.avatar?.let { (id, name) -> ShapeAvatar(id, name, SenderAvatarSize) }
                    }
                }
                ConvBubble(item, time, description, Modifier.weight(1f), actions)
            }
        }

        is ConvItem.Day ->
            Box(modifier.fillMaxWidth().padding(vertical = PillInset), contentAlignment = Alignment.Center) {
                DatePill(formats.day(item.date, today))
            }

        is ConvItem.Divider ->
            UnreadDivider(pluralStringResource(R.plurals.conv_unread, item.count, item.count), modifier)

        is ConvItem.System ->
            Box(modifier.fillMaxWidth().padding(vertical = 6.dp), contentAlignment = Alignment.Center) {
                when (val row = item.row) {
                    is SystemRow.Timer ->
                        SystemChip(timerWords(row.actor, row.seconds, row.duration), icon = ZapIcons.Timer)

                    is SystemRow.Call ->
                        SystemChip(
                            callWords(row.video, row.missed, row.length, formats.time(item.timeMs, zone)),
                            icon = when {
                                row.missed -> ZapIcons.PhoneMissed
                                row.video -> ZapIcons.Videocam
                                else -> ZapIcons.Call
                            },
                            iconTint = if (row.missed) MaterialTheme.colorScheme.error else null
                        )
                }
            }

        is ConvItem.Typing ->
            TypingBubble(
                modifier.padding(top = 8.dp),
                avatar = { ShapeAvatar(item.sender, item.name, SenderAvatarSize) }
            )

        is ConvItem.History ->
            when (item.state) {
                HistoryRowState.Loading ->
                    HistoryRow(stringResource(R.string.conv_history_loading), modifier, loading = true)

                HistoryRowState.Beginning ->
                    Box(modifier.fillMaxWidth().padding(vertical = 6.dp), contentAlignment = Alignment.Center) {
                        SystemChip(stringResource(R.string.conv_history_beginning))
                    }

                HistoryRowState.NoAnswer ->
                    HistoryRow(
                        stringResource(R.string.conv_history_no_answer),
                        modifier,
                        action = stringResource(R.string.conv_try_again),
                        onAction = onTryAgain
                    )

                HistoryRowState.Offline -> HistoryRow(stringResource(R.string.conv_history_offline), modifier)
            }
    }
}

@Composable
private fun JumpButton(state: ConversationUiState, listState: LazyListState, onJump: () -> Unit, modifier: Modifier) {
    val scope = rememberCoroutineScope()
    val show by remember {
        androidx.compose.runtime.derivedStateOf {
            listState.firstVisibleItemIndex > listState.layoutInfo.visibleItemsInfo.size.coerceAtLeast(1)
        }
    }
    val description =
        if (state.jumpCount > 0) {
            pluralStringResource(R.plurals.conv_jump, state.jumpCount, state.jumpCount)
        } else {
            stringResource(R.string.conv_jump_none)
        }
    AnimatedVisibility(show, modifier, enter = fadeIn(zapEffects()), exit = fadeOut(zapEffects())) {
        BadgedBox(badge = { if (state.jumpCount > 0) Badge { Text(state.jumpCount.toString()) } }) {
            SmallFloatingActionButton(
                onClick = {
                    onJump()
                    scope.launch {
                        val screen = listState.layoutInfo.visibleItemsInfo.size.coerceAtLeast(1)
                        if (listState.firstVisibleItemIndex <= screen * ANIMATED_SCREENS) {
                            listState.animateScrollToItem(0)
                        } else {
                            listState.scrollToItem(0)
                        }
                    }
                },
                modifier = Modifier.semantics { contentDescription = description }.testTag(JUMP_TAG),
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
            ) {
                Icon(ZapIcons.KeyboardArrowDown.painter(), null)
            }
        }
    }
}

internal const val LIST_TAG = "conversation-list"
internal const val JUMP_TAG = "conversation-jump"
internal const val COMPOSER_TAG = "conversation-composer"
