package com.xenostar.zapfast.feature.conversation.send.crop

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.annotation.DelicateCoilApi
import com.xenostar.zapfast.core.designsystem.theme.OnBlackColors
import com.xenostar.zapfast.core.designsystem.theme.SchemeSource
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme
import com.xenostar.zapfast.core.model.CropFrame
import com.xenostar.zapfast.core.model.CropHandle
import com.xenostar.zapfast.core.model.CropRect
import com.xenostar.zapfast.core.testing.Variant
import com.xenostar.zapfast.core.testing.captureScreen
import java.io.File
import kotlin.coroutines.EmptyCoroutineContext
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val WIDTH = 300
private const val HEIGHT = 400

/** AC-7 (spec 028): the crop editor on its state. */
@RunWith(AndroidJUnit4::class)
class CropEditorTest {
    @get:Rule
    val rule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private var state by mutableStateOf(CropUi("a", "", CropFrame()))
    private var cancelled = 0
    private var done = 0

    @OptIn(DelicateCoilApi::class)
    @Before
    fun aPhoto() {
        SingletonImageLoader.setUnsafe(
            ImageLoader.Builder(context)
                .fetcherCoroutineContext(EmptyCoroutineContext)
                .decoderCoroutineContext(EmptyCoroutineContext)
                .build()
        )
        val bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        val paint = Paint().apply {
            shader = LinearGradient(
                0f,
                0f,
                0f,
                HEIGHT.toFloat(),
                0xFF35506B.toInt(),
                0xFFD9A066.toInt(),
                Shader.TileMode.CLAMP
            )
        }
        Canvas(bitmap).drawRect(0f, 0f, WIDTH.toFloat(), HEIGHT.toFloat(), paint)
        val file = File(context.cacheDir, "crop.png")
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        state = CropUi("a", file.path, CropFrame())
    }

    @OptIn(DelicateCoilApi::class)
    @After
    fun restore() = SingletonImageLoader.reset()

    private fun show() = rule.setContent {
        ZapTheme(source = SchemeSource.Preview) {
            OnBlackColors {
                CropEditor(
                    state,
                    CropCallbacks({ state = state.copy(frame = it) }, { cancelled++ }, { done++ })
                )
            }
        }
    }

    @Test
    fun theButtonsDoWhatTheySay() {
        show()
        rule.onNodeWithText("Reset").assertIsNotEnabled()
        rule.onNodeWithText("Rotate").performClick()
        assertEquals(1, state.frame.turns)
        rule.onNodeWithText("Reset").assertIsEnabled().performClick()
        assertNull(state.frame.toEdit())
        rule.onNodeWithText("Done").performClick()
        rule.onNodeWithText("Cancel").performClick()
        assertEquals(1 to 1, done to cancelled)
    }

    /** From the corner inwards, then back out past the edge: the finger's way counts, not each step. */
    @Test
    fun aCornerIsDragged() {
        show()
        rule.onNodeWithContentDescription("Crop frame").performTouchInput {
            val margin = 24.dp.toPx()
            val corner = Offset(margin, margin)
            // Well past the edge first: that way back counts too.
            down(corner)
            moveBy(Offset(-margin / 2, -margin / 2))
            moveTo(corner + Offset((width - 2 * margin) / 4, (height - 2 * margin) / 4))
            up()
        }
        val rect = state.frame.rect
        assertTrue("$rect", rect.left in 0.2f..0.3f && rect.top in 0.2f..0.3f)
        assertEquals(1f to 1f, rect.right to rect.bottom)
    }

    @Test
    fun whatCannotBeReadIsSaid() {
        state = state.copy(source = "/none.png")
        show()
        rule.onNodeWithText("Couldn't read the file").assertIsDisplayed()
        rule.onNodeWithText("Done").assertIsNotEnabled()
        rule.onNodeWithText("Cancel").performClick()
        assertEquals(1, cancelled)
    }

    /** TalkBack moves each edge by a tenth, and says where the frame is. */
    @Test
    fun theEdgesMoveWithoutADrag() {
        show()
        fun act(name: String) {
            val actions = rule.onNodeWithContentDescription("Crop frame").fetchSemanticsNode()
                .config[SemanticsActions.CustomActions]
            assertEquals(8, actions.size)
            rule.runOnIdle { actions.first { it.label == name }.action() }
            rule.waitForIdle()
        }
        act("Move the left edge in")
        act("Move the bottom edge in")
        assertEquals(CropRect(0.1f, 0f, 1f, 0.9f), state.frame.rect)
        assertEquals(
            "90 percent of the width, 90 percent of the height, turned 0 degrees",
            rule.onNodeWithContentDescription("Crop frame").fetchSemanticsNode()
                .config[SemanticsProperties.StateDescription]
        )
        act("Move the left edge out")
        assertEquals(CropRect(0f, 0f, 1f, 0.9f), state.frame.rect)
    }

    @Test
    fun theNearestIsHeld() {
        val rect = Rect(100f, 100f, 300f, 300f)
        assertEquals(CropHandle.TopLeft, rect.handleAt(Offset(90f, 110f), 24f))
        assertEquals(CropHandle.Right, rect.handleAt(Offset(310f, 200f), 24f))
        assertEquals(CropHandle.Inside, rect.handleAt(Offset(200f, 200f), 24f))
        assertNull(rect.handleAt(Offset(50f, 200f), 24f))
        val small = Rect(100f, 100f, 130f, 130f)
        assertEquals("a small frame grows", CropHandle.BottomRight, small.handleAt(Offset(128f, 128f), 24f))
    }

    @Test
    fun looks() = rule.captureScreen("CropEditor", setOf(Variant.Dark, Variant.DarkLargeFont, Variant.DarkRtl)) {
        OnBlackColors {
            CropEditor(
                state.copy(frame = CropFrame(rect = CropRect(0.1f, 0.2f, 0.9f, 0.75f))),
                CropCallbacks()
            )
        }
    }

    @Test
    fun turned() = rule.captureScreen("CropEditorTurned", setOf(Variant.Dark)) {
        OnBlackColors { CropEditor(state.copy(frame = CropFrame(turns = 1)), CropCallbacks()) }
    }
}
