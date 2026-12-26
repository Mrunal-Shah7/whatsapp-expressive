package com.xenostar.zapfast.feature.conversation

import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.currentStateAsState
import com.xenostar.zapfast.core.data.JumpState
import com.xenostar.zapfast.core.designsystem.component.AttachActions
import com.xenostar.zapfast.core.designsystem.component.AttachPage
import com.xenostar.zapfast.core.designsystem.component.AttachSheetContent
import com.xenostar.zapfast.core.designsystem.component.DatePill
import com.xenostar.zapfast.core.designsystem.component.DoodleBackground
import com.xenostar.zapfast.core.designsystem.component.HIGHLIGHT_MS
import com.xenostar.zapfast.core.designsystem.component.HistoryRow
import com.xenostar.zapfast.core.designsystem.component.ShapeAvatar
import com.xenostar.zapfast.core.designsystem.component.SystemChip
import com.xenostar.zapfast.core.designsystem.component.TypingBubble
import com.xenostar.zapfast.core.designsystem.component.UnreadDivider
import com.xenostar.zapfast.core.designsystem.component.WindowOnScreenEffect
import com.xenostar.zapfast.core.designsystem.component.WindowVisibleEffect
import com.xenostar.zapfast.core.designsystem.component.ZapSheet
import com.xenostar.zapfast.core.designsystem.expressive.ZapSmallFab
import com.xenostar.zapfast.core.designsystem.generated.ZapIcons
import com.xenostar.zapfast.core.designsystem.haptics.ZapHaptic
import com.xenostar.zapfast.core.designsystem.haptics.rememberZapHaptics
import com.xenostar.zapfast.core.designsystem.motion.rememberShifting
import com.xenostar.zapfast.core.designsystem.motion.zapEffects
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme
import com.xenostar.zapfast.core.model.ForwardRequest
import com.xenostar.zapfast.core.model.MessageRef
import com.xenostar.zapfast.core.model.Receipt
import com.xenostar.zapfast.core.model.SendRules
import com.xenostar.zapfast.core.model.ViewerRequest
import com.xenostar.zapfast.feature.conversation.attach.rememberAttach
import com.xenostar.zapfast.feature.conversation.voice.LocalVoice
import com.xenostar.zapfast.feature.conversation.voice.Question
import com.xenostar.zapfast.feature.conversation.voice.RecorderEffects
import com.xenostar.zapfast.feature.conversation.voice.RecordingCallbacks
import com.xenostar.zapfast.feature.conversation.voice.RecordingQuestion
import com.xenostar.zapfast.feature.conversation.voice.RecordingUi
import com.xenostar.zapfast.feature.conversation.voice.VoiceUi
import com.xenostar.zapfast.feature.conversation.voice.isUnplayed
import com.xenostar.zapfast.feature.conversation.voice.rememberMicPermission
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** Items from the top of the list within which the next older page is asked for (plan 016). */
private const val PAGE_AHEAD = 20

/** Where the divider sits when the chat opens at it: a quarter of the list from its top. */
private const val DIVIDER_FROM_BOTTOM = 0.75f

/** How long an own message sent from further up may take to reach the list, and still not rise there. */
private const val SENT_FROM_ABOVE_MS = 2_000L

/** How long what was sent from the preview may take to reach the list. */
private const val SENT_SHOWS_MS = 5_000L

private val SenderAvatarSize = 32.dp

/** The highlight is over by then, also when a frame came late. */
private const val POINTED_SPARE_MS = 300L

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
fun ConversationRoute(
    chatId: String,
    onTop: Boolean,
    onBack: () -> Unit,
    onOpenViewer: (ViewerRequest) -> Unit = {},
    onForward: (ForwardRequest) -> Unit = {},
    onInfo: (MessageRef) -> Unit = {},
    onSend: () -> Unit = {}
) {
    val viewModel =
        hiltViewModel<ConversationViewModel, ConversationViewModel.Factory>(key = chatId) { it.create(chatId) }
    ConversationRoute(viewModel, chatId, onTop, onBack, onOpenViewer, onForward, onInfo, onSend)
}

/** The conversation on a [viewModel] made elsewhere, for tests without Hilt (change 025). */
@Composable
internal fun ConversationRoute(
    viewModel: ConversationViewModel,
    chatId: String,
    onTop: Boolean,
    onBack: () -> Unit,
    onOpenViewer: (ViewerRequest) -> Unit = {},
    onForward: (ForwardRequest) -> Unit = {},
    onInfo: (MessageRef) -> Unit = {},
    onSend: () -> Unit = {},
    rises: Rises = remember { Rises() }
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val composer by viewModel.composerUi.collectAsStateWithLifecycle()
    val media by viewModel.media.collectAsStateWithLifecycle()
    val recorder = viewModel.voice.recorder
    val recording by recorder.recording.collectAsStateWithLifecycle()
    val question by recorder.question.collectAsStateWithLifecycle()
    val latestBack by rememberUpdatedState(onBack)
    val hd by viewModel.hd.collectAsStateWithLifecycle()
    val attach = rememberAttach(SendRules.MAX_ITEMS, viewModel.camera, viewModel::onAttachProblem, viewModel::onPicked)
    val latestViewer by rememberUpdatedState(onOpenViewer)
    val latestForward by rememberUpdatedState(onForward)
    val latestInfo by rememberUpdatedState(onInfo)
    val latestSend by rememberUpdatedState(onSend)
    val context = LocalContext.current
    val resources = LocalResources.current
    val reduceMotion by rememberUpdatedState(ZapTheme.state.reduceMotion)
    val listState = rememberLazyListState()
    val snackbars = remember { SnackbarHostState() }
    val haptics by rememberUpdatedState(rememberZapHaptics())
    val uri = LocalUriHandler.current
    val microphone = rememberMicPermission { forGood -> viewModel.onMicRefused(forGood) }
    LaunchedEffect(viewModel) {
        launch { viewModel.snackbars.collect { snackbars.showSnackbar(resources.getString(it)) } }
        launch { viewModel.wantsSend.collect { if (it) latestSend() } }
        launch {
            viewModel.sentLast.collectLatest { last ->
                // Once it is in the list, which would else stay at the message it showed, or a message by now.
                withTimeoutOrNull(SENT_SHOWS_MS) {
                    val listed = snapshotFlow { state.items.any { it.key == UPLOAD_KEY + last.value } }
                    merge(listed.filter { it }.map { }, viewModel.sentAway(last)).first()
                } ?: return@collectLatest
                listState.requestScrollToItem(0)
            }
        }
        launch {
            var forget: Job? = null
            viewModel.scrollToBottom.collect {
                // At the newest message, or nearly, the message rises as it comes; a running scroll would hide that.
                if (listState.firstVisibleItemIndex == 0) return@collect
                rises.sentFromAbove = true
                forget?.cancel()
                forget = launch {
                    delay(SENT_FROM_ABOVE_MS)
                    rises.sentFromAbove = false
                }
                // On its own: a finger, or the message itself, ends the scroll, and the next send must still be heard.
                launch { if (reduceMotion) listState.scrollToItem(0) else listState.animateScrollToItem(0) }
            }
        }
        launch {
            // A new one takes the place of the notice on screen.
            viewModel.effects.collectLatest { effect ->
                when (effect) {
                    SelectionEffect.Copied -> haptics(ZapHaptic.Confirm)
                    is SelectionEffect.OpenForward -> latestForward(effect.request)
                    is SelectionEffect.OpenInfo -> latestInfo(effect.ref)
                    is SelectionEffect.Notice -> snackbars.showSnackbar(effect.text(resources))
                }
            }
        }
        launch { viewModel.voice.notices.collect { snackbars.showSnackbar(resources.getString(it)) } }
        launch {
            viewModel.mediaEffects.collect { effect ->
                when (effect) {
                    is MediaEffect.OpenViewer -> latestViewer(effect.request)
                    is MediaEffect.Notice -> snackbars.showSnackbar(resources.getString(noticeText(effect.kind)))
                }
            }
        }
    }
    RecorderEffects(recorder, microphone, snackbars) { latestBack() }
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
    WindowOnScreenEffect(viewModel::onScreen)
    ConversationScreen(
        state = state,
        chatId = chatId,
        is24Hour = is24Hour,
        onBack = { if (!recorder.onLeave()) onBack() },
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
                onClosePreview = viewModel::onClosePreview,
                onFocusTaken = viewModel::onFocusTaken,
                onPicture = viewModel::onPicture,
                onAttach = viewModel::onAttach
            ),
        attach = AttachActions(
            hd = hd,
            onHd = viewModel::onHd,
            onGallery = attach.gallery,
            onDocument = attach.document,
            onPhoto = attach.photo,
            onVideo = attach.video
        ),
        bubbleActions =
            BubbleActions(
                onReply = viewModel::onReply,
                onSelect = viewModel::onSelect,
                onForward = viewModel::onForward,
                onDelete = viewModel::onDelete,
                onQuoteTap = viewModel::onQuoteTap,
                onReactionsTap = viewModel::onReactionsTap,
                onRetry = viewModel::onRetry,
                onOpenLink = { runCatching { uri.openUri(it) } },
                onMediaTap = viewModel::onMediaTap,
                onFullScreen = viewModel::onFullScreen,
                onUndecodable = viewModel::onUndecodable,
                onCancelUpload = viewModel::onCancelUpload,
                onRetryUpload = viewModel::onRetryUpload,
                onSelectUpload = viewModel::onSelectUpload
            ),
        selectionCallbacks =
            SelectionCallbacks(
                onToggle = viewModel::onToggle,
                onClose = viewModel::onEndSelection,
                onAction = viewModel::onAction,
                onReact = viewModel::onReact,
                onClosePanel = viewModel::onClosePanel,
                onRemoveReaction = viewModel::onRemoveReaction,
                onDeleteForMe = viewModel::onDeleteForMe,
                onDeleteForEveryone = viewModel::onDeleteForEveryone,
                onBanner = viewModel::onBanner,
                onPins = viewModel::onPins,
                onPickPin = viewModel::onPickPin,
                onPin = viewModel::onPin
            ),
        onJumped = viewModel::onJumped,
        snackbars = snackbars,
        media = media,
        voice = viewModel.voice.ui,
        recording = recording,
        question = question,
        recordingCallbacks = RecordingCallbacks(
            onHold = { recorder.onHold(it, microphone.granted()) },
            onPanel = recorder::onPanel,
            onAnswer = recorder::onAnswer,
            onLeave = { recorder.onLeave() }
        ),
        onSettled = viewModel::onSettled,
        onPausePlayback = viewModel::onPausePlayback,
        rises = rises,
        failures = viewModel.failures
    )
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
    attach: AttachActions = AttachActions(),
    bubbleActions: BubbleActions = BubbleActions(),
    selectionCallbacks: SelectionCallbacks = SelectionCallbacks(),
    onJumped: () -> Unit = {},
    snackbars: SnackbarHostState = remember { SnackbarHostState() },
    fieldModifier: Modifier = Modifier,
    media: MediaUi = MediaUi(),
    voice: VoiceUi = remember { VoiceUi() },
    recording: RecordingUi = RecordingUi.None,
    question: Question? = null,
    recordingCallbacks: RecordingCallbacks = RecordingCallbacks(),
    onSettled: (List<String>) -> Unit = {},
    onPausePlayback: () -> Unit = {},
    rises: Rises = remember { Rises() },
    failures: Flow<Unit> = emptyFlow()
) {
    val rejects = remember { RejectOnce() }
    RejectEffect(failures, rejects)
    val callbacks = remember(composerCallbacks) { composerCallbacks.telling(rejects) }
    val context = LocalContext.current
    val latestPause by rememberUpdatedState(onPausePlayback)
    val players = remember { InlinePlayers(context) { latestPause() } }
    DisposableEffect(players) { onDispose { players.release() } }
    val selection = state.selection
    val latestClose by rememberUpdatedState(selectionCallbacks.onClose)
    BackHandler(enabled = selection != null) { latestClose() }
    var toolbarHeight by remember { mutableIntStateOf(0) }
    val toolbarRoom = if (selection == null) 0 else toolbarHeight
    CompositionLocalProvider(LocalConvMedia provides ConvMedia(media, players), LocalVoice provides voice) {
        val locale = LocalConfiguration.current.locales[0]
        val today = stringResource(R.string.conv_today)
        val yesterday = stringResource(R.string.conv_yesterday)
        val formats = remember(locale, is24Hour, today, yesterday) { ConvFormats(locale, is24Hour, today, yesterday) }
        val now = remember(state.items) { Instant.now(clock) }
        state.panel?.let { panel ->
            ConversationPanel(panel, selectionCallbacks) { formats.moment(it, now.toEpochMilli(), zone) }
        }
        RecordingQuestion(recording, question, recordingCallbacks)
        composer.attach?.let { page ->
            ZapSheet({ callbacks.onAttach(null) }) {
                BackHandler(page == AttachPage.Camera) { callbacks.onAttach(AttachPage.Share) }
                AttachSheetContent(page, attach, callbacks.onAttach)
            }
        }
        DoodleBackground(enabled = true, offsetY = { 0f }, modifier = modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize()) {
                // Kept while it fades out, when nothing is selected any more.
                var last by remember { mutableStateOf(selection) }
                if (selection != null) last = selection
                Crossfade(selection != null, animationSpec = zapEffects(), label = "bar") { selecting ->
                    val shown = last
                    if (selecting && shown != null) {
                        SelectionBar(shown, selectionCallbacks)
                    } else {
                        TopBar(
                            state,
                            chatId,
                            formats,
                            now.toEpochMilli(),
                            zone,
                            onBack,
                            selectionCallbacks.onBanner,
                            selectionCallbacks.onPins
                        )
                    }
                }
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
                        bubbleActions,
                        rises,
                        selectionCallbacks.onToggle,
                        onJumped,
                        with(LocalDensity.current) { toolbarRoom.toDp() }
                    )
                    InlinePlayback(state.items, listState, players, onSettled, onPausePlayback)
                    JumpLoading(state.jump, Modifier.align(Alignment.TopCenter))
                    if (selection == null) {
                        JumpButton(state, listState, onJump, Modifier.align(Alignment.BottomEnd).padding(16.dp))
                    } else {
                        selection.quickBar?.let {
                            QuickBarOverlay(it, selection.connected, listState, toolbarRoom, selectionCallbacks.onReact)
                        }
                        SelectionToolbar(
                            selection,
                            selectionCallbacks,
                            Modifier
                                .align(Alignment.BottomCenter)
                                .onSizeChanged { toolbarHeight = it.height }
                                .navigationBarsPadding()
                                .padding(start = 8.dp, end = 8.dp, top = ToolbarGap, bottom = ToolbarGap)
                        )
                    }
                    SnackbarHost(
                        snackbars,
                        Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = with(LocalDensity.current) { toolbarRoom.toDp() })
                    )
                }
                if (selection == null) {
                    ConversationComposer(
                        composer,
                        callbacks,
                        fieldModifier = fieldModifier,
                        recording = recording,
                        recordingCallbacks = recordingCallbacks
                    )
                }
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
    val latestPause by rememberUpdatedState(onPausePlayback)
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
        if (playing != null && (playing !in visible || !started)) latestPause()
        players.update(inlineWants(items, visible, media, reduce).takeIf { started } ?: InlineWants())
    }
}

internal const val MESSAGE_KEY = "m:"

/** The room round the floating toolbar (DESIGN §6: 24 dp from the bottom). */
private val ToolbarGap = 24.dp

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
    actions: BubbleActions,
    rises: Rises,
    onToggle: (String) -> Boolean,
    onJumped: () -> Unit,
    room: Dp
) {
    val items = state.items
    val latestItems by rememberUpdatedState(items)
    val latestState by rememberUpdatedState(state)
    val reduce = ZapTheme.state.reduceMotion
    val today = now.atZone(zone).toLocalDate()

    // Opening position, once (plan 016, "Screen"); kept while the viewer is in front, so the way back keeps the
    // owner's place (hands-on run, change 019).
    var opened by rememberSaveable { mutableStateOf(false) }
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
        // The end of a window without the newest messages is not the bottom; it is once they are read again.
        snapshotFlow {
            listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0 &&
                !latestState.newestTrimmed
        }.distinctUntilChanged().collect { atBottom -> if (atBottom) onAtBottom() }
    }

    // Going to a message (change 022): to the middle of the screen, and pointed out once.
    var pointedOut by remember { mutableStateOf<String?>(null) }
    val latestJumped by rememberUpdatedState(onJumped)
    LaunchedEffect(state.jump) {
        val jump = state.jump?.takeIf { it.state == JumpState.Ready } ?: return@LaunchedEffect
        val index = latestItems.indexOfFirst { it.key == MESSAGE_KEY + jump.ref.id }
        pointedOut = null
        // On its own: a finger ends the scroll, and the jump must still end.
        if (index >= 0) launch { listState.centre(index, smooth = !reduce) }.join()
        pointedOut = jump.ref.id
        latestJumped()
    }
    LaunchedEffect(pointedOut) {
        if (pointedOut == null) return@LaunchedEffect
        delay(HIGHLIGHT_MS + POINTED_SPARE_MS)
        pointedOut = null
    }

    // Following: a new newest item is shown when the owner was at the newest one, and always for the owner's own
    // message (change 018). The list keeps its first visible item by key, so after an arrival that item sits at the
    // old newest's index: one more for the message, two when a day's first message brings its date pill.
    val newestKey = items.firstOrNull()?.key
    val newest = items.firstOrNull()
    val newestIsOwn = (newest as? ConvItem.Bubble)?.message?.fromMe == true
    var previousNewest by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(newestKey) {
        val before = previousNewest
        previousNewest = newestKey
        // A window that ends before the newest message has no arrivals at its end.
        if (state.newestTrimmed || state.jump != null) return@LaunchedEffect
        if (before == null || before == newestKey || listState.atNewest()) return@LaunchedEffect
        // An upload that comes, goes or becomes its message moves nobody: sending goes to the bottom by itself.
        if (before.startsWith(UPLOAD_KEY) || newest is ConvItem.Upload) return@LaunchedEffect
        val beforeIndex = items.indexOfFirst { it.key == before }.takeIf { it >= 0 } ?: 1
        if (newestIsOwn || listState.firstVisibleItemIndex <= beforeIndex) {
            if (reduce) listState.scrollToItem(0) else listState.animateScrollToItem(0)
        }
    }

    val words = bubbleWords()
    RiseArrivals(rises, state, reduce, listState)
    val shifting = rememberShifting(remember(items) { items.map { it.key } })
    LazyColumn(
        Modifier.fillMaxSize().testTag(LIST_TAG),
        state = listState,
        reverseLayout = true,
        contentPadding = PaddingValues(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 8.dp + room)
    ) {
        items(items, key = { it.key }, contentType = { it::class }) { item ->
            val moving = rises.of(item.key)
            val rising = moving.any { item.key in it.keys }
            // Whatever is on screen moves without a bounce; only the new messages may end with one (change 025).
            val animated =
                if (reduce) {
                    Modifier.animateItem(fadeInSpec = zapEffects(), placementSpec = null, fadeOutSpec = zapEffects())
                } else {
                    Modifier.animateItem(
                        fadeInSpec = if (rising) null else zapEffects(),
                        placementSpec = if (shifting) zapEffects() else null,
                        fadeOutSpec = zapEffects()
                    ).rise(item.key, moving)
                }
            val id = (item as? ConvItem.Bubble)?.message?.id ?: item.pickId
            val picked = id != null && state.selection?.ids?.contains(id) == true
            val selecting = state.selection != null
            Selectable(item, selecting, picked, onToggle, animated) {
                ListItem(
                    item,
                    formats,
                    zone,
                    today,
                    words,
                    onTryAgain,
                    actions,
                    state.session,
                    Picking(selecting, picked, id != null && id == pointedOut) { id?.let(onToggle) }
                )
            }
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
internal fun bubbleWords(): BubbleWords {
    val edited = stringResource(R.string.conv_edited)
    val forwarded = stringResource(R.string.conv_forwarded)
    val deletedIn = stringResource(R.string.conv_deleted_in)
    val deletedOut = stringResource(R.string.conv_deleted_out)
    val onPhone = stringResource(R.string.conv_open_on_phone)
    val replyTo = stringResource(R.string.conv_reply_to)
    val waiting = stringResource(R.string.conv_waiting)
    val retryHint = stringResource(R.string.conv_retry_hint)
    val starred = stringResource(R.string.conv_starred)
    val states = mapOf(
        Receipt.Pending to stringResource(R.string.conv_state_pending),
        Receipt.Sent to stringResource(R.string.conv_state_sent),
        Receipt.Delivered to stringResource(R.string.conv_state_delivered),
        Receipt.Read to stringResource(R.string.conv_state_read),
        Receipt.Failed to stringResource(R.string.conv_state_failed)
    )
    return remember(edited, forwarded, replyTo, states, waiting, retryHint) {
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
            starred
        )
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
    actions: BubbleActions,
    session: Session?,
    picking: Picking,
    modifier: Modifier = Modifier
) {
    when (item) {
        is ConvItem.Bubble -> {
            val time = formats.time(item.message.timeMs, zone)
            val spoken = mediaSpoken(item.message.id, item.message.content, item.message.isUnplayed())
            val description =
                remember(item, time, words, spoken) { bubbleDescription(item, time, words, spoken) }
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
                ConvBubble(
                    item,
                    time,
                    description,
                    Modifier.weight(1f),
                    actions,
                    spoken?.action,
                    session,
                    picking.selecting,
                    picking.picked,
                    picking.pointedOut,
                    picking.onToggle
                )
            }
        }

        is ConvItem.Upload ->
            UploadBubble(
                item,
                formats.time(item.upload.sentAtMs, zone),
                actions,
                picking,
                modifier.fillMaxWidth().padding(top = 8.dp)
            )

        is ConvItem.Day ->
            Box(modifier.fillMaxWidth().padding(vertical = PillInset), contentAlignment = Alignment.Center) {
                DatePill(formats.day(item.date, today))
            }

        is ConvItem.Divider ->
            UnreadDivider(pluralStringResource(R.plurals.conv_unread, item.count, item.count), modifier)

        is ConvItem.System ->
            Box(modifier.fillMaxWidth().padding(vertical = 6.dp), contentAlignment = Alignment.Center) {
                when (val row = item.row) {
                    is SystemRow.Pin -> SystemChip(pinNotice(row), icon = ZapIcons.Keep)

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
private fun pinNotice(row: SystemRow.Pin): String = when {
    row.own -> stringResource(R.string.conv_pin_notice_you)
    row.who != null -> stringResource(R.string.conv_pin_notice, row.who)
    else -> stringResource(R.string.conv_pin_notice_unknown)
}

@Composable
private fun JumpButton(state: ConversationUiState, listState: LazyListState, onJump: () -> Unit, modifier: Modifier) {
    val scope = rememberCoroutineScope()
    // After a jump far back it is the only way to the newest messages.
    val trimmed by rememberUpdatedState(state.newestTrimmed)
    val show by remember {
        androidx.compose.runtime.derivedStateOf {
            trimmed || listState.firstVisibleItemIndex > listState.layoutInfo.visibleItemsInfo.size.coerceAtLeast(1)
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
            ZapSmallFab(
                ZapIcons.KeyboardArrowDown,
                description,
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
                modifier = Modifier.testTag(JUMP_TAG)
            )
        }
    }
}

internal const val LIST_TAG = "conversation-list"
internal const val JUMP_TAG = "conversation-jump"
internal const val COMPOSER_TAG = "conversation-composer"
