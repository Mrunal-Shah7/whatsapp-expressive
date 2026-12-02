package com.xenostar.zapfast.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.unit.dp
import com.xenostar.zapfast.core.designsystem.R
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme
import kotlin.math.roundToInt

/** DESIGN §8: the 240 dp tile is drawn at 220 dp. */
private val TileSize = 220.dp
private const val ALPHA_DARK = 0.07f
private const val ALPHA_LIGHT = 0.06f
private const val PARALLAX = 0.5f

/**
 * The conversation background (PRD §10.7, DESIGN §3.4, §8): `surfaceContainerLowest` (black under AMOLED) with
 * ZapFast's doodle tile tinted `onSurface` at 7 % in dark and 6 % in light. The tile moves at half of [offsetY], the
 * vertical offset in pixels the caller ties to its content (read only while drawing). [enabled] false (F-SET-3) leaves
 * the plain background.
 */
@Composable
fun DoodleBackground(
    enabled: Boolean,
    offsetY: () -> Float,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val base = MaterialTheme.colorScheme.surfaceContainerLowest
    val tint = MaterialTheme.colorScheme.onSurface.copy(alpha = if (ZapTheme.state.dark) ALPHA_DARK else ALPHA_LIGHT)
    val tile = rememberVectorPainter(ImageVector.vectorResource(R.drawable.doodle_tile))
    Box(
        modifier.drawWithCache {
            val tilePx = TileSize.toPx()
            val side = tilePx.roundToInt()
            // The tile is drawn and tinted once into a bitmap, then repeated by a shader.
            val bitmap = ImageBitmap(side, side)
            CanvasDrawScope().draw(this, layoutDirection, Canvas(bitmap), Size(tilePx, tilePx)) {
                with(tile) { draw(Size(tilePx, tilePx), colorFilter = ColorFilter.tint(tint)) }
            }
            val brush = ShaderBrush(ImageShader(bitmap, TileMode.Repeated, TileMode.Repeated))
            onDrawBehind {
                drawRect(base)
                if (enabled) {
                    val shift = (-offsetY() * PARALLAX) % tilePx
                    translate(top = shift) {
                        drawRect(
                            brush,
                            topLeft = Offset(0f, -tilePx),
                            size = Size(size.width, size.height + 2 * tilePx)
                        )
                    }
                }
            }
        }
    ) { content() }
}
