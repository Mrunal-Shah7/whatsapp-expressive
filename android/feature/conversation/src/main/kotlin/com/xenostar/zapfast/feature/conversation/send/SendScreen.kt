package com.xenostar.zapfast.feature.conversation.send

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.xenostar.zapfast.core.designsystem.component.Choice
import com.xenostar.zapfast.core.designsystem.component.ChoiceDialog
import com.xenostar.zapfast.core.designsystem.haptics.ZapHaptic
import com.xenostar.zapfast.core.designsystem.haptics.rememberZapHaptics
import com.xenostar.zapfast.core.designsystem.theme.OnBlackColors
import com.xenostar.zapfast.core.model.SendOrigin
import com.xenostar.zapfast.feature.conversation.R
import com.xenostar.zapfast.feature.conversation.attach.rememberAttach
import com.xenostar.zapfast.feature.conversation.send.crop.CropCallbacks
import com.xenostar.zapfast.feature.conversation.send.crop.CropEditor
import kotlinx.coroutines.flow.collectLatest

private val PagerMost = 440.dp
private val PagerLeast = 160.dp

/** All but the pictures. */
private const val SLOTS_AROUND = 3

/** What the owner does on the send preview. */
@Suppress("LongParameterList")
class SendCallbacks(
    val onClose: () -> Unit = {},
    val onKeep: () -> Unit = {},
    val onDiscard: () -> Unit = {},
    val onShow: (String) -> Unit = {},
    val onCaption: (String, TextFieldValue) -> Unit = { _, _ -> },
    val onHd: () -> Unit = {},
    val onViewOnce: () -> Unit = {},
    val onRemove: (String) -> Unit = {},
    val onAdd: () -> Unit = {},
    val onSend: () -> Boolean? = { true },
    val onCrop: () -> Unit = {},
    val cropping: CropCallbacks = CropCallbacks()
)

/** The send preview of [chatId], over its conversation; [onDone] leaves, sent or not. */
@Composable
fun SendRoute(chatId: String, onDone: () -> Unit) {
    SendRoute(hiltViewModel<SendViewModel, SendViewModel.Factory> { it.create(chatId) }, onDone)
}

/** The screen on a [viewModel] made elsewhere, for tests without Hilt. */
@Composable
internal fun SendRoute(viewModel: SendViewModel, onDone: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbars = remember { SnackbarHostState() }
    val resources = LocalResources.current
    val haptics by rememberUpdatedState(rememberZapHaptics())
    val latestDone by rememberUpdatedState(onDone)
    val attach =
        rememberAttach(state.room.coerceAtLeast(1), viewModel.camera, viewModel::onProblem, viewModel::onPicked)
    LaunchedEffect(viewModel) {
        viewModel.effects.collectLatest { effect ->
            when (effect) {
                SendEffect.Leave -> latestDone()

                is SendEffect.Said -> {
                    haptics(ZapHaptic.Reject)
                    snackbars.showSnackbar(effect.words.joinToString(". ") { resources.getString(it) })
                }
            }
        }
    }
    SendScreen(
        state,
        SendCallbacks(
            onClose = viewModel::onClose,
            onKeep = viewModel::onKeep,
            onDiscard = viewModel::onDiscard,
            onShow = viewModel::onShow,
            onCaption = viewModel::onCaption,
            onHd = viewModel::onHd,
            onViewOnce = viewModel::onViewOnce,
            onRemove = viewModel::onRemove,
            onAdd = { if (state.origin == SendOrigin.Document) attach.document() else attach.gallery() },
            onSend = viewModel::onSend,
            onCrop = viewModel::onCrop,
            cropping = CropCallbacks(
                onFrame = viewModel::onCropFrame,
                onCancel = viewModel::onCropCancel,
                onDone = viewModel::onCropDone
            )
        ),
        snackbars = snackbars
    )
}

/** What is about to be sent, always dark (DESIGN SendPreview): the pictures, the strip, the caption and Send. */
@Composable
fun SendScreen(
    state: SendUiState,
    callbacks: SendCallbacks,
    modifier: Modifier = Modifier,
    snackbars: SnackbarHostState = remember { SnackbarHostState() }
) = OnBlackColors {
    val latest by rememberUpdatedState(callbacks)
    BackHandler { latest.onClose() }
    LightBarIcons()
    val context = LocalContext.current
    val player = remember { PreviewPlayer(context) }
    DisposableEffect(player) { onDispose { player.release() } }
    LifecycleStartEffect(player) { onStopOrDispose { player.pause() } }
    val pager = rememberPagerState(state.items.indexOfFirst { it.id == state.current }.coerceAtLeast(0)) {
        state.items.size
    }
    FollowCurrent(pager, state) { latest.onShow(it) }
    LaunchedEffect(state.current) {
        if (player.item != null &&
            player.item != state.current
        ) {
            player.stop()
        }
    }
    if (state.crop != null) return@OnBlackColors CropEditor(state.crop, callbacks.cropping, modifier)
    Box(modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainerLowest)) {
        BoxWithConstraints(Modifier.fillMaxSize().statusBarsPadding()) {
            Stacked(
                room = maxHeight,
                modifier = Modifier.verticalScroll(rememberScrollState()),
                top = { SendTopBar(state, callbacks) },
                pictures = { SendPager(state, pager, player) },
                strip = { SendStrip(state, callbacks) },
                bottom = { SendBottom(state, callbacks) }
            )
        }
        SnackbarHost(snackbars, Modifier.align(Alignment.BottomCenter).navigationBarsPadding())
    }
    if (state.discarding) {
        ChoiceDialog(
            pluralStringResource(R.plurals.send_discard_title, state.items.size, state.items.size),
            listOf(
                Choice(stringResource(R.string.send_discard), callbacks.onDiscard),
                Choice(stringResource(R.string.send_keep), callbacks.onKeep)
            ),
            callbacks.onKeep
        )
    }
}

/**
 * The parts from the top, [bottom] at the bottom of [room]. The pictures get what is left, at most 440 dp; with less
 * than 160 dp for them it all grows past [room], and scrolls.
 */
@Suppress("LongParameterList")
@Composable
private fun Stacked(
    room: Dp,
    modifier: Modifier,
    top: @Composable () -> Unit,
    pictures: @Composable () -> Unit,
    strip: @Composable () -> Unit,
    bottom: @Composable () -> Unit
) = Layout(listOf(top, strip, bottom, pictures), modifier) { slots, constraints ->
    val free = Constraints(minWidth = constraints.maxWidth, maxWidth = constraints.maxWidth)
    val (head, thumbs, foot) = slots.take(SLOTS_AROUND).map { it.single().measure(free) }
    val taken = head.height + thumbs.height + foot.height
    val height = (room.roundToPx() - taken).coerceIn(PagerLeast.roundToPx(), PagerMost.roundToPx())
    val pager = slots.last().single().measure(Constraints.fixed(constraints.maxWidth, height))
    val total = maxOf(room.roundToPx(), taken + height)
    layout(constraints.maxWidth, total) {
        head.placeRelative(0, 0)
        pager.placeRelative(0, head.height)
        thumbs.placeRelative(0, head.height + height)
        foot.placeRelative(0, total - foot.height)
    }
}

/** The system bars' icons are light on this dark screen, and as they were after it. */
@Composable
private fun LightBarIcons() {
    val window = LocalActivity.current?.window ?: return
    DisposableEffect(window) {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        val status = controller.isAppearanceLightStatusBars
        val navigation = controller.isAppearanceLightNavigationBars
        controller.isAppearanceLightStatusBars = false
        controller.isAppearanceLightNavigationBars = false
        onDispose {
            controller.isAppearanceLightStatusBars = status
            controller.isAppearanceLightNavigationBars = navigation
        }
    }
}
