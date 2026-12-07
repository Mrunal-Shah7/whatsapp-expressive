package com.xenostar.zapfast.feature.onboarding.link

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.xenostar.zapfast.core.designsystem.generated.ZapIcons
import com.xenostar.zapfast.core.designsystem.icons.painter
import com.xenostar.zapfast.core.designsystem.shape.HeroShape
import com.xenostar.zapfast.core.designsystem.shape.toShape
import com.xenostar.zapfast.feature.onboarding.R

/**
 * The QR tile (DESIGN §8, `LinkQR-*.png`): black modules on white in both themes, so any scanner reads it, with a
 * 4-module quiet zone, a `primaryContainer` ring, and the `primary` Cookie9 `bolt` badge over at most 20% of the
 * code's width.
 */
@Composable
fun QrTile(payload: String, modifier: Modifier = Modifier, size: Dp = TILE_SIZE) {
    val matrix = remember(payload) { qrMatrix(payload) }
    val colors = MaterialTheme.colorScheme
    val description = stringResource(R.string.link_qr_description)
    Box(
        modifier
            .size(size)
            .border(RING, colors.primaryContainer, RoundedCornerShape(TILE_RADIUS))
            .padding(RING)
            .background(QR_LIGHT, RoundedCornerShape(TILE_RADIUS - RING))
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.fillMaxSize().padding(INNER_PADDING)) {
            val modules = matrix.width + QUIET_ZONE * 2
            val cell = minOf(this.size.width, this.size.height) / modules
            val origin = Offset((this.size.width - cell * modules) / 2, (this.size.height - cell * modules) / 2)
            for (y in 0 until matrix.height) {
                for (x in 0 until matrix.width) {
                    if (matrix[x, y]) {
                        drawRect(
                            QR_DARK,
                            Offset(origin.x + (x + QUIET_ZONE) * cell, origin.y + (y + QUIET_ZONE) * cell),
                            Size(cell, cell)
                        )
                    }
                }
            }
        }
        Box(
            Modifier
                .size(size * LOGO_SHARE)
                .background(colors.primary, HeroShape.Cookie9.toShape()),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                ZapIcons.Bolt.painter(filled = true),
                null,
                Modifier.size(size * LOGO_SHARE / 2),
                tint = colors.onPrimary
            )
        }
    }
}

// A QR is scanned as dark on light: fixed colours, never the scheme's (plan 007).
private val QR_DARK = Color.Black
private val QR_LIGHT = Color.White
private val TILE_SIZE = 300.dp
private val TILE_RADIUS = 36.dp
private val RING = 6.dp
private val INNER_PADDING = 8.dp
private const val QUIET_ZONE = 4
private const val LOGO_SHARE = 0.16f
