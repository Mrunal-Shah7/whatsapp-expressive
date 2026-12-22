package com.xenostar.zapfast.feature.conversation

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.xenostar.zapfast.core.designsystem.motion.zapSpatial
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** The most a new message may pass its place: less than the smallest gap between two bubbles (3 dp). */
private val MostPast = 2.dp

/** Items that arrived together (their [keys], newest first) and move to their place as one block (change 025). */
internal class Rise(val keys: Set<String>) {
    /** How much of the way is left, 1 to 0; its spring goes a little past 0. */
    val left = Animatable(1f)

    /** How far below its place the block starts, in px; NaN until the list has laid it out, and unseen until then. */
    var distance by mutableFloatStateOf(Float.NaN)
        private set

    suspend fun run(list: LazyListState, spec: FiniteAnimationSpec<Float>) {
        val newest = keys.first()
        val shown =
            snapshotFlow { list.layoutInfo.visibleItemsInfo }.first { shown -> shown.any { it.key == newest } }
        // A typing bubble that stays is below the new message, which comes up from behind it.
        val index = shown.first { it.key == newest }.index
        distance = shown.filter { it.key in keys || it.index < index }.sumOf { it.size }.toFloat()
        left.animateTo(0f, spec)
    }
}

/** Which of a conversation's items rise (plan 025, "New messages rise"): what was shown, and what is on its way. */
class Rises internal constructor() {
    /** The keys already shown; null before the first loaded state. */
    private var known: Set<String>? = null
    private var session: Session? = null

    internal var running by mutableStateOf<List<Rise>>(emptyList())

    /** An own message was sent from further up: the list scrolls to it, so it does not rise as well. */
    internal var sentFromAbove = false

    internal fun of(key: String): Rise? = running.lastOrNull { key in it.keys }

    /**
     * The keys of the newest items that have just arrived, newest first, and that may rise; empty when there are none.
     * Whatever is decided, all of [items] are known afterwards.
     */
    internal fun arrivals(items: List<ConvItem>, session: Session?): Set<String> {
        val before = known
        val here = session != null && session == this.session
        this.session = session
        known = items.mapTo(HashSet(items.size)) { it.key }
        if (before == null || !here || replaced(before, items)) {
            running = emptyList()
            return emptySet()
        }
        val fresh =
            items
                .asSequence()
                .filterNot { it is ConvItem.Typing && it.key in before }
                .takeWhile { it.key !in before && it !is ConvItem.History }
                .toList()
        // In an empty chat, the first messages may also be history that has just loaded.
        val history =
            before.none(::isMessage) && fresh.any { item -> timeOf(item)?.let { it < session.sinceMs } == true }
        return if (history || takeSentFromAbove(fresh)) emptySet() else fresh.mapTo(LinkedHashSet()) { it.key }
    }

    /** None of the messages shown before is left: the window was read again. */
    private fun replaced(before: Set<String>, items: List<ConvItem>) =
        before.any(::isMessage) && items.none { isMessage(it.key) && it.key in before }

    /** Whether the newest of [fresh] is the own message the list has just scrolled to; asked once for each. */
    private fun takeSentFromAbove(fresh: List<ConvItem>): Boolean {
        val own = (fresh.firstOrNull() as? ConvItem.Bubble)?.message?.fromMe == true
        return (own && sentFromAbove).also { if (it) sentFromAbove = false }
    }

    private fun isMessage(key: String) = key.startsWith("m:") || key.startsWith("s:")

    private fun timeOf(item: ConvItem): Long? = when (item) {
        is ConvItem.Bubble -> item.message.timeMs
        is ConvItem.System -> item.timeMs
        else -> null
    }
}

/** At the newest message, or so near that a new one is scrolled to. */
private fun LazyListState.follows() =
    Snapshot.withoutReadObservation { firstVisibleItemIndex == 0 && !isScrollInProgress }

/** At the very bottom, where there is nothing left to scroll to. */
internal fun LazyListState.atNewest() = firstVisibleItemIndex == 0 && firstVisibleItemScrollOffset == 0

/** Starts a [Rise] for what arrives while the list is at the newest message; called before the list is composed. */
@Composable
internal fun RiseArrivals(rises: Rises, state: ConversationUiState, reduce: Boolean, list: LazyListState) {
    val scope = rememberCoroutineScope()
    val spec = zapSpatial<Float>()
    val arrived =
        remember(rises, state.items, state.loaded, state.session) {
            val keys = if (state.loaded) rises.arrivals(state.items, state.session) else emptySet()
            if (keys.isEmpty() || !list.follows()) return@remember null
            // Ends at the newest in the very next layout; the messages glide there from where they were.
            list.requestScrollToItem(0)
            if (reduce) null else Rise(keys).also { rises.running += it }
        }
    LaunchedEffect(arrived) {
        if (arrived == null) return@LaunchedEffect
        // In the list's scope: the next arrival ends this effect, not the rise.
        scope.launch {
            arrived.run(list, spec)
            rises.running -= arrived
        }
    }
    LaunchedEffect(reduce) { if (reduce) rises.running = emptyList() }
}

/** An item on its way up: drawn below its place and fading in, behind an item that stays below it. */
internal fun Modifier.rise(rise: Rise?): Modifier = if (rise == null) {
    this
} else {
    zIndex(-1f).graphicsLayer {
        if (rise.distance.isNaN()) {
            alpha = 0f
        } else {
            translationY = (rise.distance * rise.left.value).coerceAtLeast(-MostPast.toPx())
            alpha = (1f - rise.left.value).coerceIn(0f, 1f)
        }
    }
}
