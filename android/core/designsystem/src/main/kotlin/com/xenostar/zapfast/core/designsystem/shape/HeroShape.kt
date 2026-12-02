@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.xenostar.zapfast.core.designsystem.shape

import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Shape
import androidx.graphics.shapes.CornerRounding
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.rectangle

/** The six hero shapes of DESIGN §5.3, in its order (the order [heroShapeFor] indexes). */
enum class HeroShape { Cookie9, Clover4, Sunny, SoftBurst, Cookie6, Cookie4 }

/** A chat's hero shape: the same for a chat on every start and every phone (DESIGN §5.3). */
fun heroShapeFor(chatId: String): HeroShape =
    HeroShape.entries[Math.floorMod(chatId.hashCode(), HeroShape.entries.size)]

/** The hero shape as a Compose shape. */
@Composable
fun HeroShape.toShape(): Shape = polygon().toShape()

internal fun HeroShape.polygon(): RoundedPolygon = when (this) {
    HeroShape.Cookie9 -> MaterialShapes.Cookie9Sided
    HeroShape.Clover4 -> MaterialShapes.Clover4Leaf
    HeroShape.Sunny -> MaterialShapes.Sunny
    HeroShape.SoftBurst -> MaterialShapes.SoftBurst
    HeroShape.Cookie6 -> MaterialShapes.Cookie6Sided
    HeroShape.Cookie4 -> MaterialShapes.Cookie4Sided
}

internal val CirclePolygon: RoundedPolygon get() = MaterialShapes.Circle

internal val PillPolygon: RoundedPolygon get() = MaterialShapes.Pill

private const val SEND_SIDE = 56f
private const val SEND_RADIUS = 18f

/** The send button's rounded square: 56 dp with an 18 dp radius (DESIGN §6), normalized like MaterialShapes. */
internal val SendSquarePolygon: RoundedPolygon by lazy {
    RoundedPolygon
        .rectangle(width = 2f, height = 2f, rounding = CornerRounding(2f * SEND_RADIUS / SEND_SIDE))
        .normalized()
}
