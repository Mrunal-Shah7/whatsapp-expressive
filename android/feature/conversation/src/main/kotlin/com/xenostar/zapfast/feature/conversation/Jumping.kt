package com.xenostar.zapfast.feature.conversation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.xenostar.zapfast.core.data.Jump
import com.xenostar.zapfast.core.data.JumpState
import com.xenostar.zapfast.core.designsystem.component.HistoryRow
import com.xenostar.zapfast.core.designsystem.motion.zapEffects
import kotlin.math.abs

/** The list animates to a message at most this many screens away. */
internal const val ANIMATED_SCREENS = 3

/** What going to a message far back is waiting for. */
@Composable
internal fun JumpLoading(jump: Jump?, modifier: Modifier) {
    AnimatedVisibility(
        jump?.state == JumpState.Loading,
        modifier,
        enter = fadeIn(zapEffects()),
        exit = fadeOut(zapEffects())
    ) { HistoryRow(stringResource(R.string.conv_jump_loading), loading = true) }
}

/** Goes to the message in the middle of the list: smoothly when it is near. */
internal suspend fun LazyListState.centre(index: Int, smooth: Boolean) {
    val room = layoutInfo.viewportSize.height
    val size = layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }?.size
    val screen = layoutInfo.visibleItemsInfo.size.coerceAtLeast(1)
    if (smooth && abs(index - firstVisibleItemIndex) <= screen * ANIMATED_SCREENS) {
        animateScrollToItem(index, -(room - (size ?: 0)) / 2)
    } else {
        scrollToItem(index, -room / 2)
    }
    // Its height is known only now that it is laid out.
    val item = layoutInfo.visibleItemsInfo.firstOrNull { it.index == index } ?: return
    scrollToItem(index, -(room - item.size).coerceAtLeast(0) / 2)
}
