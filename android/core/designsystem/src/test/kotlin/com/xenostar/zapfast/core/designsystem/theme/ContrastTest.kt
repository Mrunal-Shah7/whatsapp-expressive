package com.xenostar.zapfast.core.designsystem.theme

import android.app.UiModeManager
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.compose.runtime.remember
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.util.ReflectionHelpers

/** AC-2 and AC-7 (spec 024): the phone's contrast setting is followed while ZapFast is open. */
@RunWith(AndroidJUnit4::class)
class ContrastTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val sdk = Build.VERSION.SDK_INT
    private var raised = false
    private var beside: Any? = null
    private var contrast = -1.0

    @After
    fun restore() = ReflectionHelpers.setStaticField(Build.VERSION::class.java, "SDK_INT", sdk)

    private fun setContrast(level: Float) {
        rule.runOnUiThread { shadowOf(rule.activity.getSystemService(UiModeManager::class.java)).setContrast(level) }
        rule.waitForIdle()
    }

    private fun show() {
        rule.setContent {
            ZapTheme {
                raised = ZapTheme.state.raisedContrast
                beside = remember { Any() }
                contrast = rememberPhoneContrast()
            }
        }
        rule.waitForIdle()
    }

    @Test
    fun raisingAndLoweringIsFollowed() {
        show()
        assertFalse(raised)
        val first = beside
        setContrast(0.5f)
        assertTrue(raised)
        assertSame(first, beside)
        setContrast(0f)
        assertFalse(raised)
        assertSame(first, beside)
    }

    /** Lowered contrast is standard: text never gets weaker. */
    @Test
    fun loweredContrastIsStandard() {
        setContrast(-0.5f)
        show()
        assertFalse(raised)
        assertEquals(0.0, contrast, 0.0)
    }

    /** Android 13 has no such setting; asking for it would crash. */
    @Test
    fun beforeAndroid14ItIsStandard() {
        setContrast(1f)
        ReflectionHelpers.setStaticField(Build.VERSION::class.java, "SDK_INT", Build.VERSION_CODES.TIRAMISU)
        rule.setContent { contrast = rememberPhoneContrast() }
        rule.waitForIdle()
        assertEquals(0.0, contrast, 0.0)
    }
}
