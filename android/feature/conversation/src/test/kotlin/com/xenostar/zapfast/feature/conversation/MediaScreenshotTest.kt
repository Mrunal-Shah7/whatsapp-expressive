package com.xenostar.zapfast.feature.conversation

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.os.Looper
import android.provider.Settings
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.designsystem.theme.SchemeSource
import com.xenostar.zapfast.core.model.Attachment
import com.xenostar.zapfast.core.model.DownloadFailure
import com.xenostar.zapfast.core.model.DownloadState
import com.xenostar.zapfast.core.model.MediaKind
import com.xenostar.zapfast.core.model.MessageContent
import com.xenostar.zapfast.core.model.Preview
import com.xenostar.zapfast.core.model.Receipt
import com.xenostar.zapfast.core.samples.SampleConversations
import com.xenostar.zapfast.core.testing.Variant
import com.xenostar.zapfast.core.testing.captureScreen
import java.io.ByteArrayOutputStream
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

/**
 * Spec 019, "Bubbles": received media in each state before its file is drawn, in Maya's chat with the design's sample
 * media (DESIGN §12): a photo to download, one downloading, the goat video that failed, the trail map PDF and a GIF
 * no longer on WhatsApp's servers.
 */
@RunWith(AndroidJUnit4::class)
class MediaScreenshotTest {
    @get:Rule
    val rule = createComposeRule()

    private val resolver get() = ApplicationProvider.getApplicationContext<Context>().contentResolver

    private fun setAnimatorScale(scale: Float) {
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, scale)
        resolver.notifyChange(Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE), null)
        shadowOf(Looper.getMainLooper()).idle()
    }

    @Before
    fun still() = setAnimatorScale(0f)

    @After
    fun restore() = setAnimatorScale(1f)

    /** A small JPEG drawn at test time: a dusk gradient, as the design's sample pictures are. */
    private fun preview(from: Int, to: Int): Preview {
        val bitmap = Bitmap.createBitmap(PREVIEW_SIZE, PREVIEW_SIZE * 3 / 4, Bitmap.Config.ARGB_8888)
        val paint = Paint().apply {
            shader = LinearGradient(0f, 0f, 0f, bitmap.height.toFloat(), from, to, Shader.TileMode.CLAMP)
        }
        Canvas(bitmap).drawRect(0f, 0f, bitmap.width.toFloat(), bitmap.height.toFloat(), paint)
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
        return Preview(out.toByteArray())
    }

    @Suppress("LongParameterList")
    private fun media(
        id: String,
        fromMe: Boolean,
        minute: Int,
        kind: MediaKind,
        attachment: Attachment,
        caption: String? = null
    ) = SampleConversations.mayaMessages[0].copy(
        id = id,
        fromMe = fromMe,
        timeMs = SampleConversations.mayaMessages[0].timeMs + minute * MINUTE_MS,
        content = MessageContent.Media(kind, attachment, caption)
    )

    @Test
    fun mediaStates() = rule.captureScreen(
        "ConvMedia",
        setOf(Variant.Dark, Variant.Light, Variant.DarkLargeFont, Variant.DarkRtl)
    ) {
        val sky = preview(0xFF6D5A7A.toInt(), 0xFFE7B08A.toInt())
        val field = preview(0xFF4F6B3A.toInt(), 0xFFB9C98A.toInt())
        val messages = listOf(
            media(
                "p1",
                fromMe = false,
                1,
                MediaKind.Photo,
                Attachment("image/jpeg", 184_000L, 1600, 1200, null, null, null, null, sky)
            ),
            media(
                "p2",
                fromMe = true,
                2,
                MediaKind.Photo,
                Attachment("image/jpeg", 2_100_000L, 1200, 1600, null, null, null, null, sky),
                "The view from last time"
            ),
            media(
                "v1",
                fromMe = false,
                3,
                MediaKind.Video,
                Attachment("video/mp4", 8_400_000L, 1280, 720, 135, null, null, null, field),
                "Tiny goat at the farm"
            ),
            media(
                "d1",
                fromMe = false,
                4,
                MediaKind.Document,
                Attachment("application/pdf", 2_400_000L, null, null, null, "Trail map.pdf", 3, null, null)
            ),
            media(
                "g1",
                fromMe = true,
                5,
                MediaKind.Gif,
                Attachment("video/mp4", 640_000L, 480, 270, null, null, null, null, field)
            )
        )
        val conversation = SampleConversations.mayaConversation.copy(messages = messages)
        SampleConversationScreen(
            mayaState.copy(items = sampleItems(conversation, group = false)),
            media = MediaUi(
                downloads = mapOf(
                    "p2" to DownloadState.Running(40),
                    "v1" to DownloadState.Failed(DownloadFailure.Other),
                    "g1" to DownloadState.Failed(DownloadFailure.Unavailable)
                )
            )
        )
    }

    /** AC-9 (spec 024): on photos without a caption the ticks are the dark theme's, in light too. */
    @Test
    fun ticksOnPhotos() = rule.captureScreen(
        "ConvPhotoTicks",
        setOf(Variant.Dark, Variant.Light),
        source = SchemeSource.Fixed(0xFF7A6BC1.toInt(), 0.0)
    ) {
        val sky = preview(0xFF6D5A7A.toInt(), 0xFFE7B08A.toInt())
        val photo = Attachment("image/jpeg", 2_100_000L, 1600, 1200, null, null, null, null, sky)
        val messages = listOf(Receipt.Read, Receipt.Delivered).mapIndexed { i, receipt ->
            media("t$i", fromMe = true, i, MediaKind.Photo, photo).copy(receipt = receipt)
        }
        val conversation = SampleConversations.mayaConversation.copy(messages = messages)
        SampleConversationScreen(mayaState.copy(items = sampleItems(conversation, group = false)))
    }

    private companion object {
        const val PREVIEW_SIZE = 32
        const val JPEG_QUALITY = 80
        const val MINUTE_MS = 60_000L
    }
}
