package com.xenostar.zapfast.feature.conversation.send

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.input.TextFieldValue
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.annotation.DelicateCoilApi
import com.xenostar.zapfast.core.model.DraftReply
import com.xenostar.zapfast.core.model.UploadKind
import com.xenostar.zapfast.core.testing.Variant
import com.xenostar.zapfast.core.testing.captureScreen
import com.xenostar.zapfast.core.testing.captureZap
import java.io.File
import kotlin.coroutines.EmptyCoroutineContext
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode

/** The send preview (DESIGN SendPreview), without its pictures: tests draw none. Always dark. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SendScreenshotTest {
    @get:Rule
    val rule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()

    /** The pictures are decoded on the test's own thread, so every image has them. */
    @OptIn(DelicateCoilApi::class)
    @Before
    fun decodeHere() = SingletonImageLoader.setUnsafe(
        ImageLoader.Builder(context)
            .fetcherCoroutineContext(EmptyCoroutineContext)
            .decoderCoroutineContext(EmptyCoroutineContext)
            .build()
    )

    @OptIn(DelicateCoilApi::class)
    @After
    fun restore() = SingletonImageLoader.reset()

    /** A made-up picture: a sky down to a field. */
    private fun picture(id: String): String {
        val bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        val paint = Paint().apply {
            shader = LinearGradient(0f, 0f, 0f, HEIGHT.toFloat(), SKY, FIELD, Shader.TileMode.CLAMP)
        }
        Canvas(bitmap).drawRect(0f, 0f, WIDTH.toFloat(), HEIGHT.toFloat(), paint)
        val file = File(context.cacheDir, "$id.png")
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return file.path
    }

    private fun page(id: String, kind: UploadKind, tooLarge: Boolean = false): SendPage {
        val picture = if (kind == UploadKind.Document) null else picture(id)
        return page(id, kind, tooLarge, picture)
    }

    private fun page(id: String, kind: UploadKind, tooLarge: Boolean, picture: String?) = SendPage(
        id,
        kind,
        picture.orEmpty(),
        picture,
        "Trail map.pdf".takeIf {
            kind == UploadKind.Document
        },
        2_400_000L,
        tooLarge
    )

    private val three get() = SendUiState(
        title = "Maya Rodriguez",
        avatarId = "maya",
        items = listOf(page("a", UploadKind.Photo), page("b", UploadKind.Video), page("c", UploadKind.Document)),
        current = "a",
        caption = TextFieldValue("Summit day"),
        hd = true,
        showsHd = true,
        canSend = true
    )

    @Test
    fun several() = rule.captureScreen(
        "SendPreview",
        setOf(Variant.Dark, Variant.Light, Variant.DarkLargeFont, Variant.DarkRtl)
    ) { SendScreen(three, SendCallbacks()) }

    @Test
    fun onePhoto() = rule.captureScreen("SendPreviewOne", setOf(Variant.Dark)) {
        SendScreen(
            three.copy(
                items = three.items.take(1),
                caption = TextFieldValue(""),
                reply = DraftReply("m", "Maya", "Did you see the trail conditions update?", null),
                showsViewOnce = true,
                viewOnce = true
            ),
            SendCallbacks()
        )
    }

    @Test
    fun aVideoTooLarge() = rule.captureScreen("SendPreviewLarge", setOf(Variant.Dark)) {
        SendScreen(
            three.copy(
                items = listOf(page("a", UploadKind.Photo), page("b", UploadKind.Video, tooLarge = true)),
                current = "b",
                canSend = false
            ),
            SendCallbacks()
        )
    }

    @Test
    fun aDocument() = rule.captureScreen("SendPreviewDocument", setOf(Variant.Dark)) {
        SendScreen(three.copy(current = "c"), SendCallbacks())
    }

    /** With the keyboard up, or on a small screen, the picture gives way first. */
    @Test
    fun aLowScreen() = rule.captureZap("SendPreviewLow", setOf(Variant.Dark), heightDp = 420) {
        SendScreen(three, SendCallbacks())
    }

    private companion object {
        const val WIDTH = 300
        const val HEIGHT = 400
        const val SKY = 0xFF35506B.toInt()
        const val FIELD = 0xFFD9A066.toInt()
    }
}
