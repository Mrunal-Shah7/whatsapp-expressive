package com.xenostar.zapfast.feature.mediaviewer

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.xenostar.zapfast.core.data.PipParams
import com.xenostar.zapfast.core.model.MediaKind

/** Tells which item the pager rests on, and keeps it on that item when items are added before it. */
@Composable
internal fun FollowItem(pager: PagerState, state: ViewerUiState, onRest: (String) -> Unit) {
    val items = state.items
    val latestItems by rememberUpdatedState(items)
    val latestRest by rememberUpdatedState(onRest)
    LaunchedEffect(pager) {
        snapshotFlow { pager.settledPage }.collect { page -> latestItems.getOrNull(page)?.let { latestRest(it.id) } }
    }
    LaunchedEffect(items, state.current) {
        val index = items.indexOfFirst { it.id == state.current }
        if (index >= 0 && index != pager.currentPage && !pager.isScrollInProgress) pager.scrollToPage(index)
    }
}

/** A page that is no downloaded video leaves nothing for the picture-in-picture window; nor does the closed viewer. */
@Composable
internal fun PipOnlyForVideos(item: ViewerItem?, onPip: (PipParams?) -> Unit) {
    val latestPip by rememberUpdatedState(onPip)
    val video = item?.kind == MediaKind.Video && item.path != null
    LaunchedEffect(video) { if (!video) latestPip(null) }
    DisposableEffect(Unit) { onDispose { latestPip(null) } }
}

@Composable
internal fun SystemBars(visible: Boolean) {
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
