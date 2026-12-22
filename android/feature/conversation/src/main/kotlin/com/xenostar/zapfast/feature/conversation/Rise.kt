package com.xenostar.zapfast.feature.conversation

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.xenostar.zapfast.core.designsystem.motion.zapEffects
import com.xenostar.zapfast.core.designsystem.motion.zapSpatial
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** The key of [ConvItem.Typing]. */
private const val TYPING_KEY = "typing"

/** Longer than any glide takes: the default speed's effects spring is at rest in about a fifth of a second. */
private const val GLIDE_MS = 400L

/** The most a new message may pass its place: less than the smallest gap between two bubbles (3 dp). */
private val MostPast = 2.dp

/** More new items than this at once are not arrivals: the newest page was read again (the jump button). */
private const val MOST_AT_ONCE = 20

/**
 * Items that arrived together (their [keys], newest first) and move to their place as one block (change 025). [below]
 * is the height of what stays under them (a typing bubble), [from] how far the list was from the newest message, in px.
 */
internal class Rise(val keys: Set<String>, val below: Int, val from: Int) {
    /** How much of the block's way is left, 1 to 0; its spring goes a little past 0. */
    val left = Animatable(1f)

    /** The same for the messages on screen, without going past; only when the list was not quite at the newest. */
    private val glide = Animatable(if (from > 0) 1f else 0f)

    /** Each item's height, told as it is measured: before anything is placed, so the first frame is right already. */
    private val heights = mutableStateMapOf<String, Int>()

    fun measured(key: String, height: Int) {
        if (heights[key] != height) heights[key] = height
    }

    /** How far below its place [key] is drawn, in px. */
    fun offset(key: String, mostPast: Float): Float {
        val block = heights.values.sum()
        return when (key) {
            in keys -> ((block + below + from) * left.value).coerceAtLeast(-mostPast)
            TYPING_KEY -> from * glide.value
            else -> (block + from) * glide.value
        }
    }

    /** Whether [key], on screen before, is moved by this rise and not by the list's own animation. */
    fun carries(key: String) = from > 0 && key !in keys

    suspend fun run(rise: AnimationSpec<Float>, glide: AnimationSpec<Float>) = coroutineScope {
        launch { this@Rise.glide.animateTo(0f, glide) }
        left.animateTo(0f, rise)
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

    /** The rises that move [key]: its own, and one that started a little further up. */
    internal fun of(key: String): List<Rise> = running.filter { key in it.keys || it.carries(key) }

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

    /** None of the messages shown before is left, or many are newer than they: the window was read again. */
    private fun replaced(before: Set<String>, items: List<ConvItem>): Boolean {
        val newest = items.indexOfFirst { isMessage(it.key) && it.key in before }
        return before.any(::isMessage) && (newest < 0 || newest > MOST_AT_ONCE)
    }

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

/** At the very bottom, where there is nothing left to scroll to. */
internal fun LazyListState.atNewest() = firstVisibleItemIndex == 0 && firstVisibleItemScrollOffset == 0

/** Starts a [Rise] for what arrives while the list is at the newest message; called before the list is composed. */
@Composable
internal fun RiseArrivals(rises: Rises, state: ConversationUiState, reduce: Boolean, list: LazyListState) {
    val scope = rememberCoroutineScope()
    val rise = zapSpatial<Float>()
    val glide = zapEffects<Float>()
    val arrived =
        remember(rises, state.items, state.loaded, state.session) {
            val keys = if (state.loaded) rises.arrivals(state.items, state.session) else emptySet()
            if (keys.isEmpty()) return@remember null
            Snapshot.withoutReadObservation { list.follow(keys, reduce) }?.also { rises.running += it }
        }
    LaunchedEffect(arrived) {
        if (arrived == null) return@LaunchedEffect
        // In the list's scope: the next arrival ends this effect, not the rise.
        scope.launch {
            arrived.run(rise, glide)
            rises.running -= arrived
        }
    }
    LaunchedEffect(reduce) { if (reduce) rises.running = emptyList() }
}

/**
 * From the newest message, or so near it that a new one is scrolled to: ends at the newest in the very next layout, and
 * answers the [Rise] that draws everything on its way there. Null when there is none: further up, scrolling, [reduce].
 */
private fun LazyListState.follow(keys: Set<String>, reduce: Boolean): Rise? {
    if (firstVisibleItemIndex > 0 || isScrollInProgress) return null
    val typing = layoutInfo.visibleItemsInfo.firstOrNull { it.key == TYPING_KEY && it.key !in keys }
    val rise = Rise(keys, below = typing?.size ?: 0, from = firstVisibleItemScrollOffset)
    requestScrollToItem(0)
    return rise.takeUnless { reduce }
}

/**
 * Whether items have just come or gone, so that the others glide to their new place. When only a size changes (a
 * reaction, the message box, the keyboard) they follow at once: gliding after it, one would slide over the next.
 */
@Composable
internal fun rememberShifting(items: List<ConvItem>): Boolean {
    val keys = remember(items) { items.map { it.key } }
    var settled by remember { mutableStateOf(keys) }
    LaunchedEffect(keys) {
        delay(GLIDE_MS)
        settled = keys
    }
    return keys != settled
}

/** An item on its way: a new one comes up behind what stays below it, and fades in. */
internal fun Modifier.rise(key: String, rises: List<Rise>): Modifier {
    if (rises.isEmpty()) return this
    val own = rises.lastOrNull { key in it.keys }
    val drawn =
        graphicsLayer {
            translationY = rises.sumOf { it.offset(key, MostPast.toPx()).toDouble() }.toFloat()
            if (own != null) alpha = (1f - own.left.value).coerceIn(0f, 1f)
        }
    return if (own == null) drawn else drawn.zIndex(-1f).tellHeight { own.measured(key, it) }
}

private fun Modifier.tellHeight(told: (Int) -> Unit) = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    told(placeable.height)
    layout(placeable.width, placeable.height) { placeable.place(0, 0) }
}
