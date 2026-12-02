package com.xenostar.zapfast.core.designsystem.component

import android.os.Looper
import android.provider.Settings
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.designsystem.theme.SchemeSource
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

/** AC-7 (spec 005): a hero morphs to a circle on press; "Remove animations" makes it instant and stops the rotation. */
@RunWith(AndroidJUnit4::class)
class HeroAvatarMotionTest {
    @get:Rule
    val rule = createComposeRule()

    private val resolver get() = ApplicationProvider.getApplicationContext<android.content.Context>().contentResolver

    private fun setAnimatorScale(scale: Float) {
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, scale)
        resolver.notifyChange(Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE), null)
        shadowOf(Looper.getMainLooper()).idle()
    }

    @After
    fun restore() = setAnimatorScale(1f)

    private fun SemanticsNodeInteraction.progress() = fetchSemanticsNode().config[ZapMorphProgressKey]

    private fun SemanticsNodeInteraction.rotation() = fetchSemanticsNode().config[ZapRotationKey]

    @Test
    fun pressMorphsAndReducedMotionMakesItInstant() {
        rule.mainClock.autoAdvance = false
        rule.setContent {
            ZapTheme(source = SchemeSource.Preview) {
                ShapeAvatar(
                    "chat-1",
                    "Maya Rodriguez",
                    148.dp,
                    Modifier.testTag(TAG),
                    hero = true,
                    motion = AvatarMotion.Rotate
                )
            }
        }
        val avatar = rule.onNodeWithTag(TAG)
        rule.mainClock.advanceTimeBy(FRAME * 2)

        // With motion on: the press animates through intermediate shapes, and the shape turns.
        val turnedFrom = avatar.rotation()
        avatar.performTouchInput { down(center) }
        rule.mainClock.advanceTimeBy(FRAME * 3)
        val midway = avatar.progress()
        assertTrue("midway $midway", midway > 0f && midway < 1f)
        rule.mainClock.advanceTimeBy(2_000)
        assertEquals(1f, avatar.progress(), 0.001f)
        assertNotEquals(turnedFrom, avatar.rotation())
        avatar.performTouchInput { up() }
        rule.mainClock.advanceTimeBy(2_000)
        assertEquals(0f, avatar.progress(), 0.001f)

        // "Remove animations" switched on while the avatar is shown.
        setAnimatorScale(0f)
        rule.mainClock.advanceTimeBy(FRAME * 2)
        avatar.performTouchInput { down(center) }
        // The change lands within a few frames (state, recomposition, the snap) and never passes through a middle.
        val seen =
            List(4) {
                rule.mainClock.advanceTimeBy(FRAME)
                avatar.progress()
            }
        assertTrue("seen $seen", seen.all { it == 0f || it == 1f })
        assertEquals(1f, seen.last(), 0.001f)
        val stoppedAt = avatar.rotation()
        rule.mainClock.advanceTimeBy(5_000)
        assertEquals(stoppedAt, avatar.rotation(), 0.001f)
    }

    private companion object {
        const val TAG = "hero"
        const val FRAME = 16L
    }
}
