package com.xenostar.zapfast.feature.chats

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.zIndex
import com.xenostar.zapfast.core.designsystem.component.WindowOnScreenEffect
import com.xenostar.zapfast.core.designsystem.motion.rememberShifting
import com.xenostar.zapfast.core.designsystem.motion.zapEffects
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * The chats in both lists whose own place changed: all but the longest subsequence that kept its order. Rows that only
 * make room are not among them. When two neighbours swap, the one that went up is the one that moved.
 */
internal fun movedRows(before: List<String>, after: List<String>): Set<String> {
    if (before == after) return emptySet()
    val old = HashMap<String, Int>(before.size)
    before.forEachIndexed { index, key -> old[key] = index }
    val both = after.filter { it in old }
    // Patience sorting: ends[n] is where the best subsequence of n + 1 rows ends, the one that ends lowest in the old
    // list. So of two equally long ones it keeps the row that was further up, and the other one has moved.
    val ends = ArrayList<Int>()
    val previous = IntArray(both.size) { -1 }
    both.forEachIndexed { index, key ->
        val place = old.getValue(key)
        val found = ends.binarySearch { old.getValue(both[it]).compareTo(place) }
        val length = -(found + 1)
        if (length > 0) previous[index] = ends[length - 1]
        if (length == ends.size) ends += index else ends[length] = index
    }
    val kept = HashSet<String>()
    var index = ends.lastOrNull() ?: -1
    while (index >= 0) {
        kept += both[index]
        index = previous[index]
    }
    return both.filterTo(LinkedHashSet()) { it !in kept }
}

/** A row on its way: it is drawn over the others, and fades in with [fade] if it was out of view. */
internal class RowMark(val place: Int, val fade: Animatable<Float, AnimationVector1D>?)

/** What one change of the order asks of the rows: nothing at once, or a glide for all but [jump]. */
internal class RowChange(
    val atOnce: Boolean,
    val jump: Set<String> = emptySet(),
    val fades: List<Animatable<Float, AnimationVector1D>> = emptyList()
)

/**
 * What the chat list knows of its own past (plan 026, "Rows that move"): the order last drawn, which rows were in view
 * and whether the owner has been away. It is kept in memory only, because it holds chat ids, and outlives the list's
 * composition with the view model.
 */
class RowMoves {
    private var order: List<String>? = null
    private var inView: List<String> = emptyList()
    private var back: Job? = null

    /** The list has not been on screen, or not for two frames yet: what changed meanwhile is drawn at once. */
    internal var away = true
        private set

    /** The rows last drawn. */
    internal var drawn: List<ChatRowUi> = emptyList()

    internal var marks by mutableStateOf<Map<String, RowMark>>(emptyMap())

    internal fun leave(list: LazyListState? = null) {
        back?.cancel()
        away = true
        // A row that was still fading in would be nearly invisible in the first frame on coming back.
        marks = emptyMap()
        if (list != null) inView = list.keysInView()
    }

    /** [settled] ends once the order that came meanwhile has been drawn. */
    internal fun comeBack(settled: Job) {
        back?.cancel()
        back = settled
        settled.invokeOnCompletion { if (it == null) away = false }
    }

    /** The first row in view would take the list with it: it has moved while the owner scrolls. */
    internal fun wouldFollow(next: List<String>, list: LazyListState): Boolean {
        val before = order?.takeIf { !away && it != next }
        val first = Snapshot.withoutReadObservation { list.keysInView() }.firstOrNull()
        return before != null && first != null && first in movedRows(before, next)
    }

    /**
     * Takes [next] as the order drawn from now on, puts [list] where it should stand, and says how the rows get there.
     */
    internal fun change(next: List<String>, list: LazyListState, still: Boolean): RowChange {
        val before = order
        order = next
        // The first list, or a list that comes back as it was: a restored place stands.
        if (before == null || before == next) return RowChange(atOnce = true)
        val moved = movedRows(before, next)
        val places = HashMap<String, Int>(next.size)
        next.forEachIndexed { index, key -> places[key] = index }
        val shown = list.keysInView().ifEmpty { inView }
        val partly = list.firstVisibleItemIndex == 0 && list.firstVisibleItemScrollOffset > 0
        val first = list.stand(shown, moved, places)
        val atOnce = still || away || partly
        // There is no layout yet: as many rows as were in view, from where the list will stand. If all were, there may
        // be room for more.
        val view = first until first + if (shown.size == before.size) next.size else shown.size
        val known = before.toHashSet()
        val new = next.subList(minOf(first, next.size), minOf(view.last + 1, next.size)).filter { it !in known }
        if (atOnce) marks = emptyMap()
        return if (atOnce) RowChange(atOnce = true) else mark(moved + new, places, shown.toSet(), view)
    }

    /** Marks the rows of [changed] that are on their way; the marks of an earlier change stay until all is at rest. */
    private fun mark(changed: Set<String>, places: Map<String, Int>, was: Set<String>, view: IntRange): RowChange {
        val marked = HashMap<String, RowMark>()
        for ((key, mark) in marks) places[key]?.let { marked[key] = RowMark(it, mark.fade) }
        val jump = HashSet<String>()
        val fades = ArrayList<Animatable<Float, AnimationVector1D>>()
        for (key in changed) {
            val place = places.getValue(key)
            when {
                // Out of view: gone at once, and the gap closes.
                place !in view -> {
                    marked -= key
                    jump += key
                }

                key in was -> marked[key] = RowMark(place, marked[key]?.fade)

                // It comes in: at its place at once, fading in.
                else -> {
                    val fade = Animatable(0f)
                    marked[key] = RowMark(place, fade)
                    jump += key
                    fades += fade
                }
            }
        }
        marks = marked
        return RowChange(atOnce = false, jump, fades)
    }

    /**
     * Where the list stands after a change, unless the owner is scrolling it: at its top it stays there; further down
     * the first row in view that has neither moved nor gone takes the first one's place. Answers the first index in
     * view.
     */
    private fun LazyListState.stand(shown: List<String>, moved: Set<String>, places: Map<String, Int>): Int {
        val index = firstVisibleItemIndex
        val scrolling = isScrollInProgress
        val anchor = if (scrolling) shown.firstOrNull() else shown.firstOrNull { it !in moved && it in places }
        val stands =
            when {
                index == 0 && !scrolling -> 0
                else -> places[anchor] ?: index.coerceAtMost((places.size - 1).coerceAtLeast(0))
            }
        val stays = index > 0 && !away && anchor != null && anchor == shown.first()
        if (!scrolling && !stays) requestScrollToItem(stands, if (index == 0) 0 else firstVisibleItemScrollOffset)
        return stands
    }
}

/**
 * Compose keeps a row that leaves until the glides are over, just above the list's edge or, with the first row partly
 * hidden, over that one. It is not in view then, and must not be seen.
 */
private fun LazyListState.shows(key: String) = layoutInfo.visibleItemsInfo.any { it.key == key }

private fun LazyListState.keysInView(): List<String> = layoutInfo.visibleItemsInfo.map { it.key as String }

/** The rows to draw, and how they get to their places. */
internal class DrawnRows(
    val rows: List<ChatRowUi>,
    val list: LazyListState,
    val gliding: Boolean,
    val change: RowChange,
    val marks: Map<String, RowMark>
)

/**
 * The rows as the list draws them (spec 026, "Rows glide to their new place" and "Where the list stands"); called
 * before the list is composed. [still] draws every change at once: while syncing, and under reduced motion.
 */
@Composable
internal fun rememberDrawnRows(rows: List<ChatRowUi>, moves: RowMoves, list: LazyListState, still: Boolean): DrawnRows {
    val scope = rememberCoroutineScope()
    WindowOnScreenEffect { on ->
        if (on) moves.comeBack(scope.launch { repeat(2) { withFrameNanos { } } }) else moves.leave()
    }
    DisposableEffect(moves, list) { onDispose { moves.leave(list) } }
    val next = remember(rows) { rows.map { it.id.value } }
    // Drawn in the old order until the scroll ends; only then is the scroll's end waited for.
    val held = remember(next, moves.drawn) { moves.wouldFollow(next, list) } && list.isScrollInProgress
    val shown = if (held) moves.drawn.updatedFrom(rows) else rows
    moves.drawn = shown
    val order = if (held) shown.map { it.id.value } else next
    val change = remember(moves, order) {
        Snapshot.withoutReadObservation { moves.change(order, list, still) }
    }
    val fade = zapEffects<Float>()
    LaunchedEffect(change) {
        // In the list's own scope: the next change ends this effect, not the fades.
        change.fades.forEach { scope.launch { it.animateTo(1f, fade) } }
    }
    val shifting = rememberShifting(order)
    LaunchedEffect(shifting) { if (!shifting) moves.marks = emptyMap() }
    return DrawnRows(shown, list, shifting && !change.atOnce, change, moves.marks)
}

/** These rows in their order, each as [rows] has it now: a held order does not hold back a preview or a badge. */
private fun List<ChatRowUi>.updatedFrom(rows: List<ChatRowUi>): List<ChatRowUi> {
    val now = rows.associateBy { it.id }
    return map { now[it.id] ?: it }
}

/**
 * How the row [key] gets to its place. The list only knows a row's old place if the row had an animation before the
 * change, so there is always one: a fade-out that takes no time, as a chat that leaves is simply gone (plan 026,
 * "Tried").
 */
@Composable
internal fun Modifier.rowMove(item: LazyItemScope, key: String, drawn: DrawnRows, background: Color): Modifier {
    val glides = drawn.gliding && key !in drawn.change.jump
    val placement = if (glides) zapEffects<IntOffset>() else null
    val moving = with(item) { animateItem(fadeInSpec = null, placementSpec = placement, fadeOutSpec = snap()) }
    val mark = drawn.marks[key]
    if (mark == null) {
        val leaves = drawn.gliding && key in drawn.change.jump
        return if (leaves) moving.graphicsLayer { alpha = if (drawn.list.shows(key)) 1f else 0f } else moving
    }
    // Over the rows it passes; of two, the one that ends higher.
    return moving
        .zIndex(1f + 1f / (1 + mark.place))
        .graphicsLayer { alpha = mark.fade?.value ?: 1f }
        .background(background)
}
