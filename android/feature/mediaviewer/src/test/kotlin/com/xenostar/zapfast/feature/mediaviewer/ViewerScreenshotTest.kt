package com.xenostar.zapfast.feature.mediaviewer

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.os.Looper
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.annotation.DelicateCoilApi
import com.github.takahirom.roborazzi.captureRoboImage
import com.xenostar.zapfast.core.designsystem.theme.SchemeSource
import com.xenostar.zapfast.core.designsystem.theme.ThemeMode
import com.xenostar.zapfast.core.designsystem.theme.ThemePrefs
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme
import com.xenostar.zapfast.core.model.DownloadState
import com.xenostar.zapfast.core.model.MediaKind
import com.xenostar.zapfast.core.model.Preview
import com.xenostar.zapfast.core.testing.RaisedViolet
import com.xenostar.zapfast.core.testing.Variant
import com.xenostar.zapfast.core.testing.captureScreen
import com.xenostar.zapfast.core.testing.zapRoborazziOptions
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlin.coroutines.EmptyCoroutineContext
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

/**
 * AC-6 (spec 019): the viewer and the video player at 390 × 844 dp, beside `docs/design/screens/Viewer-*.png` and
 * `VideoPlayer-*.png`, with the design's sample people and captions (DESIGN §12). The pictures are gradients drawn
 * at test time; the player has no file to play, so it shows its controls over black. Differences are in build.md.
 */
@RunWith(AndroidJUnit4::class)
class ViewerScreenshotTest {
    @get:Rule
    val rule = createComposeRule()

    private val context get() = ApplicationProvider.getApplicationContext<Context>()

    private fun setAnimatorScale(scale: Float) {
        Settings.Global.putFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, scale)
        context.contentResolver.notifyChange(Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE), null)
        shadowOf(Looper.getMainLooper()).idle()
    }

    /** The pictures are decoded on the test's own thread, so every image has them. */
    @OptIn(DelicateCoilApi::class)
    @Before
    fun still() {
        setAnimatorScale(0f)
        SingletonImageLoader.setUnsafe(
            ImageLoader
                .Builder(context)
                .fetcherCoroutineContext(EmptyCoroutineContext)
                .decoderCoroutineContext(EmptyCoroutineContext)
                .build()
        )
    }

    @OptIn(DelicateCoilApi::class)
    @After
    fun restore() {
        setAnimatorScale(1f)
        SingletonImageLoader.reset()
    }

    private fun jpeg(width: Int, height: Int, from: Int, to: Int): ByteArray {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val paint = Paint().apply {
            shader = LinearGradient(0f, 0f, 0f, height.toFloat(), from, to, Shader.TileMode.CLAMP)
        }
        Canvas(bitmap).drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
        return out.toByteArray()
    }

    private fun time(daysAgo: Long, hour: Int, minute: Int): Long =
        LocalDate.now().minusDays(daysAgo).atTime(LocalTime.of(hour, minute))
            .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    @Suppress("LongParameterList")
    private fun item(
        id: String,
        kind: MediaKind,
        colors: Pair<Int, Int>,
        sender: String,
        timeMs: Long,
        caption: String? = null,
        downloaded: Boolean = true
    ): ViewerItem {
        val bytes = jpeg(PICTURE_WIDTH, PICTURE_HEIGHT, colors.first, colors.second)
        val path = if (downloaded && kind == MediaKind.Photo) {
            File(context.cacheDir, "$id.jpg").apply { writeBytes(bytes) }.path
        } else if (downloaded) {
            File(context.cacheDir, "$id.mp4").path
        } else {
            null
        }
        return ViewerItem(
            id = id,
            kind = kind,
            path = path,
            preview = Preview(jpeg(PREVIEW_SIZE, PREVIEW_SIZE * 3 / 4, colors.first, colors.second)),
            mime = if (kind == MediaKind.Video) "video/mp4" else "image/jpeg",
            fileName = null,
            caption = caption,
            sender = sender,
            timeMs = timeMs,
            width = PICTURE_WIDTH,
            height = PICTURE_HEIGHT
        )
    }

    private val album get() = listOf(
        0xFF5E4024.toInt() to 0xFF8C6A45.toInt(),
        0xFF6E3048.toInt() to 0xFF9A5070.toInt(),
        0xFF332A2A.toInt() to 0xFF4A3E3E.toInt(),
        0xFF5C3F4A.toInt() to 0xFFD9A3BB.toInt(),
        0xFFEDBB93.toInt() to 0xFFF3D0B0.toInt(),
        0xFF6E3048.toInt() to 0xFF8A4060.toInt(),
        0xFF3D3436.toInt() to 0xFF564A4D.toInt()
    ).mapIndexed { index, colors ->
        item(
            "p$index",
            MediaKind.Photo,
            colors,
            "Maya Rodriguez",
            time(0, 12, 41 - (ALBUM_CURRENT - index).coerceAtLeast(0)),
            caption = "The view from last time".takeIf { index == ALBUM_CURRENT }
        )
    }

    /** The album around the photo opened, its caption and the strip, beside `Viewer-*.png`. */
    @Test
    fun viewer() = rule.captureScreen("Viewer") {
        val items = album
        ViewerScreen(
            ViewerUiState(items = items, current = items[ALBUM_CURRENT].id, canReply = true, online = true),
            startMs = 0L,
            onBack = {},
            onDownload = {},
            onOpenWith = {}
        )
    }

    /** A video opened alone: the player's controls, beside `VideoPlayer-*.png`. */
    @Test
    fun videoPlayer() = rule.captureScreen("VideoPlayer") { Player() }

    /** AC-9 (spec 024): in light too, the accents on black are the dark theme's, at high contrast as well. */
    @Test
    fun videoPlayerRaised() = rule.captureScreen(
        "VideoPlayerRaised",
        setOf(Variant.Light),
        source = RaisedViolet
    ) { Player() }

    /** The whole caption's sheet, a window of its own: a normal light or dark sheet with its line. */
    @Test
    fun captionSheetRaised() {
        rule.setContent {
            ZapTheme(ThemePrefs(ThemeMode.Dark), RaisedViolet) {
                CaptionSheet("The view from last time, before the rain: https://trails.example.org") {}
            }
        }
        rule.waitForIdle()
        rule.onNode(isDialog()).captureRoboImage("src/test/snapshots/CaptionRaised-dark.png", zapRoborazziOptions)
    }

    /** Review of change 022: offline, what needs the connection is dimmed in a video's menu too. */
    @Test
    fun videoMenuOffline() {
        rule.setContent { ZapTheme(ThemePrefs(ThemeMode.Dark), SchemeSource.Preview) { Player(online = false) } }
        rule.onNodeWithContentDescription("More options").performClick()
        rule.waitForIdle()
        rule.onNode(isPopup()).captureRoboImage("src/test/snapshots/VideoMenuOffline-dark.png", zapRoborazziOptions)
    }

    @Composable
    private fun Player(online: Boolean = true) {
        val video = item(
            "v1",
            MediaKind.Video,
            0xFF5E4024.toInt() to 0xFFB08E72.toInt(),
            "Lena Fischer",
            time(1, 18, 12),
            caption = "Tiny goat at the farm"
        )
        ViewerScreen(
            ViewerUiState(items = listOf(video), current = video.id, canReply = true, online = online),
            startMs = 0L,
            onBack = {},
            onDownload = {},
            onOpenWith = {}
        )
    }

    /** A photo still downloading in the viewer: its blurred preview and the ring with cancel. */
    @Test
    fun viewerDownloading() = rule.captureScreen("ViewerDownloading") {
        val photo = item(
            "p9",
            MediaKind.Photo,
            0xFF5C3F4A.toInt() to 0xFFD9A3BB.toInt(),
            "Maya Rodriguez",
            time(0, 12, 41),
            caption = "The view from last time",
            downloaded = false
        )
        ViewerScreen(
            ViewerUiState(
                items = listOf(photo),
                current = photo.id,
                downloads = mapOf(photo.id to DownloadState.Running(RUNNING_PERCENT)),
                canReply = true,
                online = true
            ),
            startMs = 0L,
            onBack = {},
            onDownload = {},
            onOpenWith = {}
        )
    }

    private companion object {
        const val PICTURE_WIDTH = 400
        const val PICTURE_HEIGHT = 300
        const val PREVIEW_SIZE = 32
        const val JPEG_QUALITY = 80
        const val ALBUM_CURRENT = 3
        const val RUNNING_PERCENT = 40
    }
}
