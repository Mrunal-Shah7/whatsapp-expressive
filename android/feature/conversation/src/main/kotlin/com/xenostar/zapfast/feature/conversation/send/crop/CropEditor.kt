package com.xenostar.zapfast.feature.conversation.send.crop

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.snap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImagePainter
import coil3.compose.rememberAsyncImagePainter
import coil3.request.ImageRequest
import com.xenostar.zapfast.core.designsystem.expressive.ZapButton
import com.xenostar.zapfast.core.designsystem.expressive.ZapButtonStyle
import com.xenostar.zapfast.core.designsystem.expressive.ZapWavyCircularProgress
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme
import com.xenostar.zapfast.core.model.CropFrame
import com.xenostar.zapfast.core.model.CropHandle
import com.xenostar.zapfast.core.model.CropRect
import com.xenostar.zapfast.feature.conversation.R
import kotlin.math.abs
import kotlin.math.roundToInt

/** The least a finger can hold, and so the least the frame can be. */
private val Least = 48.dp
private val Corner = 24.dp
private val CornerWidth = 4.dp
private val LineWidth = 1.dp
private const val DIM = 0.6f
private const val THIRDS = 3
private const val STEP = 0.1f
private const val QUARTER = 90f
private const val TURNS = 4
private const val PERCENT = 100

/** The photo [source] of the item [id] in the crop editor, with its [frame] so far. */
data class CropUi(val id: String, val source: String, val frame: CropFrame) {
    override fun toString(): String = "CropUi(id=$id, frame=$frame)"
}

class CropCallbacks(val onFrame: (CropFrame) -> Unit = {}, val onCancel: () -> Unit = {}, val onDone: () -> Unit = {})

/**
 * Crop and rotate (spec 028), over the send preview and always dark: the photo on black with a free frame, thirds and
 * eight handles. Back is Cancel.
 */
@Composable
internal fun CropEditor(state: CropUi, callbacks: CropCallbacks, modifier: Modifier = Modifier) {
    val latest by rememberUpdatedState(callbacks)
    BackHandler { latest.onCancel() }
    var shown by remember(state.source) { mutableStateOf(false) }
    Column(
        modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainerLowest).safeDrawingPadding(),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            ZapButton(callbacks.onCancel, style = ZapButtonStyle.Text) { Text(stringResource(R.string.crop_cancel)) }
            ZapButton(callbacks.onDone, enabled = shown) { Text(stringResource(R.string.crop_done)) }
        }
        Photo(state, callbacks.onFrame, {
            shown = true
        }, Modifier.weight(1f).fillMaxWidth().padding(horizontal = 32.dp))
        Row(
            Modifier.fillMaxWidth().padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally)
        ) {
            ZapButton(
                { callbacks.onFrame(state.frame.turned()) },
                style = ZapButtonStyle.Tonal,
                enabled = shown
            ) {
                Text(stringResource(R.string.crop_rotate))
            }
            ZapButton(
                { callbacks.onFrame(CropFrame()) },
                style = ZapButtonStyle.Text,
                enabled = state.frame.toEdit() != null
            ) { Text(stringResource(R.string.crop_reset)) }
        }
    }
}

/** The photo as large as there is room for it, turned, with the frame over it. */
@Composable
private fun Photo(state: CropUi, onFrame: (CropFrame) -> Unit, onShown: () -> Unit, modifier: Modifier) =
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val context = LocalContext.current
        // Enough for the screen, whichever way the photo is turned.
        val most = maxOf(constraints.maxWidth, constraints.maxHeight)
        val request = remember(state.source, most) {
            ImageRequest.Builder(context).data(state.source).size(most).build()
        }
        val painter = rememberAsyncImagePainter(request)
        val loading by painter.state.collectAsState()
        val size = painter.intrinsicSize.takeIf { it.isSpecified && it.minDimension > 0f }
        if (loading is AsyncImagePainter.State.Error) {
            Text(
                stringResource(R.string.upload_unreadable),
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.bodyLarge
            )
            return@BoxWithConstraints
        }
        if (loading !is AsyncImagePainter.State.Success || size == null) {
            ZapWavyCircularProgress(null)
            return@BoxWithConstraints
        }
        val latestShown by rememberUpdatedState(onShown)
        LaunchedEffect(Unit) { latestShown() }
        val sideways = state.frame.turns % 2 == 1
        val (wide, high) = if (sideways) size.height to size.width else size.width to size.height
        val scale = minOf(maxWidth.value / wide, maxHeight.value / high)
        val angle = turning(state.frame.turns)
        Image(
            painter,
            null,
            Modifier
                .requiredSize((size.width * scale).dp, (size.height * scale).dp)
                .graphicsLayer { rotationZ = angle.value },
            contentScale = ContentScale.FillBounds
        )
        Frame(state.frame, (wide * scale).dp, (high * scale).dp, onFrame)
    }

/** The layer's angle: each quarter turn goes on from where it was, and at once under reduced motion. */
@Composable
private fun turning(turns: Int): Animatable<Float, *> {
    val angle = remember { Animatable(-QUARTER * turns) }
    var shown by remember { mutableIntStateOf(turns) }
    val spec = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    val still = ZapTheme.state.reduceMotion
    LaunchedEffect(turns) {
        val more = (turns - shown + TURNS) % TURNS
        shown = turns
        val target = angle.targetValue - QUARTER * if (more == TURNS - 1) -1 else more
        angle.animateTo(target, if (still) snap() else spec)
    }
    return angle
}

@Composable
private fun Frame(frame: CropFrame, width: Dp, height: Dp, onFrame: (CropFrame) -> Unit) {
    val now by rememberUpdatedState(frame)
    val change by rememberUpdatedState(onFrame)
    val leastWidth = Least / width
    val leastHeight = Least / height
    val edges = LocalDensity.current.run { Least.toPx() }
    val words = stringResource(R.string.crop_frame)
    val rect = frame.rect
    val place = stringResource(
        R.string.crop_state,
        ((rect.right - rect.left) * PERCENT).roundToInt(),
        ((rect.bottom - rect.top) * PERCENT).roundToInt(),
        frame.turns * QUARTER.toInt()
    )

    fun moved(handle: CropHandle, dx: Float, dy: Float) = change(now.dragged(handle, dx, dy, leastWidth, leastHeight))

    val actions = listOf(
        action(R.string.crop_left_in) { moved(CropHandle.Left, STEP, 0f) },
        action(R.string.crop_left_out) { moved(CropHandle.Left, -STEP, 0f) },
        action(R.string.crop_top_in) { moved(CropHandle.Top, 0f, STEP) },
        action(R.string.crop_top_out) { moved(CropHandle.Top, 0f, -STEP) },
        action(R.string.crop_right_in) { moved(CropHandle.Right, -STEP, 0f) },
        action(R.string.crop_right_out) { moved(CropHandle.Right, STEP, 0f) },
        action(R.string.crop_bottom_in) { moved(CropHandle.Bottom, 0f, -STEP) },
        action(R.string.crop_bottom_out) { moved(CropHandle.Bottom, 0f, STEP) }
    )
    // Larger than the photo by half a finger, so that a handle at its edge can be held from outside.
    Box(
        Modifier
            .requiredSize(width + Least, height + Least)
            .semantics {
                contentDescription = words
                stateDescription = place
                liveRegion = LiveRegionMode.Polite
                customActions = actions
            }.pointerInput(leastWidth, leastHeight) {
                val margin = edges / 2
                val photo = Size(size.width - edges, size.height - edges)
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val from = now
                    val held = from.rect.on(photo).handleAt(down.position - Offset(margin, margin), margin)
                        ?: return@awaitEachGesture
                    down.consume()
                    // From where it began: what was past the edge must come back the same way.
                    drag(down.id) { finger ->
                        val by = finger.position - down.position
                        finger.consume()
                        change(from.dragged(held, by.x / photo.width, by.y / photo.height, leastWidth, leastHeight))
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.requiredSize(width, height)) { frame(frame.rect.on(size)) }
        for (x in listOf(rect.left, rect.right)) {
            for (y in listOf(rect.top, (rect.top + rect.bottom) / 2, rect.bottom)) NoBackGesture(width * x, height * y)
        }
    }
}

/**
 * A handle near the screen's side is dragged without going back. For the handles alone: Android keeps no more than
 * 200 dp of each side free of its gesture, less than most photos are high.
 */
@Composable
private fun BoxScope.NoBackGesture(x: Dp, y: Dp) = Box(
    Modifier.align(AbsoluteAlignment.TopLeft).absoluteOffset(x, y).size(Least).systemGestureExclusion()
)

@Composable
private fun action(words: Int, act: () -> Unit) = CustomAccessibilityAction(stringResource(words)) {
    act()
    true
}

private fun CropRect.on(size: Size) =
    Rect(left * size.width, top * size.height, right * size.width, bottom * size.height)

/** What a finger at [point] holds: the nearest edges within [reach], else the inside, else nothing. */
internal fun Rect.handleAt(point: Offset, reach: Float): CropHandle? =
    if (inflate(reach).contains(point)) nearest(point, reach) else null

private fun Rect.nearest(point: Offset, reach: Float): CropHandle {
    // Of two edges as near as that, the nearer: a small frame can still be made larger both ways.
    val left = abs(point.x - left) <= reach && abs(point.x - left) <= abs(point.x - right)
    val right = !left && abs(point.x - right) <= reach
    val top = abs(point.y - top) <= reach && abs(point.y - top) <= abs(point.y - bottom)
    val bottom = !top && abs(point.y - bottom) <= reach
    val held = listOf(left, top, right, bottom)
    if (held.none { it }) return CropHandle.Inside
    return CropHandle.entries.first { listOf(it.left, it.top, it.right, it.bottom) == held }
}

private fun DrawScope.frame(kept: Rect) {
    val dark = Color.Black.copy(alpha = DIM)
    drawRect(dark, size = Size(size.width, kept.top))
    drawRect(dark, Offset(0f, kept.bottom), Size(size.width, size.height - kept.bottom))
    drawRect(dark, Offset(0f, kept.top), Size(kept.left, kept.height))
    drawRect(dark, Offset(kept.right, kept.top), Size(size.width - kept.right, kept.height))
    val line = LineWidth.toPx()
    for (third in 1 until THIRDS) {
        val x = kept.left + kept.width * third / THIRDS
        val y = kept.top + kept.height * third / THIRDS
        drawLine(Color.White.copy(alpha = DIM), Offset(x, kept.top), Offset(x, kept.bottom), line)
        drawLine(Color.White.copy(alpha = DIM), Offset(kept.left, y), Offset(kept.right, y), line)
    }
    drawRect(Color.White, kept.topLeft, kept.size, style = Stroke(line * 2))
    val long = Corner.toPx()
    val thick = CornerWidth.toPx()
    fun stroke(from: Offset, to: Offset) = drawLine(Color.White, from, to, thick, StrokeCap.Round)
    for ((corner, x, y) in listOf(
        Triple(kept.topLeft, 1, 1),
        Triple(kept.topRight, -1, 1),
        Triple(kept.bottomLeft, 1, -1),
        Triple(kept.bottomRight, -1, -1)
    )) {
        stroke(corner, corner + Offset(long * x, 0f))
        stroke(corner, corner + Offset(0f, long * y))
    }
    for (edge in listOf(kept.topCenter, kept.bottomCenter)) {
        stroke(edge - Offset(long / 2, 0f), edge + Offset(long / 2, 0f))
    }
    for (edge in listOf(kept.centerLeft, kept.centerRight)) {
        stroke(edge - Offset(0f, long / 2), edge + Offset(0f, long / 2))
    }
}
