package com.xenostar.zapfast.core.media.voice

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import androidx.core.graphics.createBitmap
import java.io.ByteArrayOutputStream

/**
 * A chat's initials on its colour, as `ShapeAvatar` shows them, for a notification (owner, 2026-12-22: until the core
 * gives the app avatars). The colours are the phone's own, as a notification has no theme.
 */
internal object InitialsBitmap {
    private const val SIZE = 256
    private const val TEXT = 96f
    private const val PNG_QUALITY = 100

    /** `ShapeAvatar`'s six tones, tn1 to tn6: the ground, then what is on it. */
    private val tones = listOf(
        android.R.color.system_accent1_100 to android.R.color.system_accent1_900,
        android.R.color.system_accent2_100 to android.R.color.system_accent2_900,
        android.R.color.system_accent3_100 to android.R.color.system_accent3_900,
        android.R.color.system_neutral1_100 to android.R.color.system_neutral1_900,
        android.R.color.system_accent1_600 to android.R.color.system_accent1_0,
        android.R.color.system_accent3_600 to android.R.color.system_neutral1_10
    )

    fun draw(context: Context, initials: String?, tone: Int): Bitmap {
        val (ground, ink) = tones[Math.floorMod(tone, tones.size)]
        val bitmap = createBitmap(SIZE, SIZE)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = context.getColor(ground) }
        val middle = SIZE / 2f
        canvas.drawCircle(middle, middle, middle, paint)
        paint.color = context.getColor(ink)
        if (initials.isNullOrBlank()) {
            // The person icon: a head, and shoulders.
            canvas.drawCircle(middle, SIZE * HEAD_AT, SIZE * HEAD, paint)
            canvas.drawArc(
                SIZE * SHOULDERS,
                SIZE * SHOULDERS_AT,
                SIZE * (1 - SHOULDERS),
                SIZE * SHOULDERS_END,
                HALF_TURN,
                HALF_TURN,
                true,
                paint
            )
        } else {
            paint.textSize = TEXT
            paint.textAlign = Paint.Align.CENTER
            paint.typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            canvas.drawText(initials, middle, middle - (paint.ascent() + paint.descent()) / 2, paint)
        }
        return bitmap
    }

    fun png(context: Context, initials: String?, tone: Int): ByteArray = ByteArrayOutputStream().use { out ->
        draw(context, initials, tone).compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, out)
        out.toByteArray()
    }

    private const val HEAD_AT = 0.38f
    private const val HEAD = 0.14f
    private const val SHOULDERS = 0.24f
    private const val SHOULDERS_AT = 0.56f
    private const val SHOULDERS_END = 0.96f
    private const val HALF_TURN = 180f
}
