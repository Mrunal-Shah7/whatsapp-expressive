package com.xenostar.zapfast.core.model

private const val TURNS = 4

/** What a finger holds of the crop frame: a corner, an edge, or the inside, which moves the whole frame. */
enum class CropHandle(val left: Boolean, val top: Boolean, val right: Boolean, val bottom: Boolean) {
    TopLeft(true, true, false, false),
    Top(false, true, false, false),
    TopRight(false, true, true, false),
    Right(false, false, true, false),
    BottomRight(false, false, true, true),
    Bottom(false, false, false, true),
    BottomLeft(true, false, false, true),
    Left(true, false, false, false),
    Inside(true, true, true, true)
}

/**
 * The part of a photo that is kept while it is being cropped (plan 028, "Crop and rotate"): [turns] quarter turns
 * anticlockwise, 0 to 3, and [rect] in fractions of the turned photo.
 */
data class CropFrame(val turns: Int = 0, val rect: CropRect = Whole) {
    /** The photo turned once more, anticlockwise; the frame turns with it. */
    fun turned(): CropFrame =
        CropFrame((turns + 1) % TURNS, CropRect(rect.top, 1 - rect.right, rect.bottom, 1 - rect.left))

    /**
     * [handle] moved by [dx] and [dy], in fractions of the photo. The frame stays within the photo, and no narrower
     * than [leastWidth] nor lower than [leastHeight]; a frame already smaller does not get smaller still.
     */
    fun dragged(handle: CropHandle, dx: Float, dy: Float, leastWidth: Float, leastHeight: Float): CropFrame {
        val (left, right) = moved(rect.left, rect.right, dx, handle.left, handle.right, leastWidth)
        val (top, bottom) = moved(rect.top, rect.bottom, dy, handle.top, handle.bottom, leastHeight)
        return copy(rect = CropRect(left, top, right, bottom))
    }

    /** One direction of a drag: both ends move together, or one does up to [least] from the other. */
    @Suppress("LongParameterList")
    private fun moved(
        start: Float,
        end: Float,
        by: Float,
        startMoves: Boolean,
        endMoves: Boolean,
        least: Float
    ): Pair<Float, Float> {
        val room = minOf(least, end - start)
        return when {
            startMoves && endMoves -> by.coerceIn(-start, 1 - end).let { start + it to end + it }
            startMoves -> (start + by).coerceIn(0f, end - room) to end
            endMoves -> start to (end + by).coerceIn(start + room, 1f)
            else -> start to end
        }
    }

    /** Null for the whole photo as it was. */
    fun toEdit(): PhotoEdit? = if (turns == 0 && rect == Whole) null else PhotoEdit(turns, rect.takeIf { it != Whole })

    companion object {
        val Whole = CropRect(0f, 0f, 1f, 1f)

        /** The frame a photo's last [edit] left. */
        fun of(edit: PhotoEdit?): CropFrame = CropFrame(edit?.quarterTurns ?: 0, edit?.crop ?: Whole)
    }
}
