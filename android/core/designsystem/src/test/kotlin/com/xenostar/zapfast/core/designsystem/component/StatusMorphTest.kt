package com.xenostar.zapfast.core.designsystem.component

import android.os.Looper
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.designsystem.generated.ZapIcons
import com.xenostar.zapfast.core.designsystem.shape.HeroShape
import com.xenostar.zapfast.core.designsystem.theme.SchemeSource
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme
import com.xenostar.zapfast.core.testing.Variant
import com.xenostar.zapfast.core.testing.captureZap
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

private val both = setOf(Variant.Dark, Variant.Light)

/** Change 007 (AC-13): the link status's indicator and the permission badges, their morphs and reduced motion. */
@RunWith(AndroidJUnit4::class)
class StatusMorphTest {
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

    @Test
    fun doneMorphsFromTheCircle() {
        rule.mainClock.autoAdvance = false
        var status: ZapStatus by mutableStateOf(ZapStatus.Loading)
        rule.setContent {
            ZapTheme(source = SchemeSource.Preview) { ZapStatusIndicator(status, Modifier.testTag(TAG)) }
        }
        rule.mainClock.advanceTimeBy(FRAME * 2)
        status = ZapStatus.Done
        Snapshot.sendApplyNotifications()
        rule.mainClock.advanceTimeBy(FRAME * 4)
        val midway = rule.onNodeWithTag(TAG).progress()
        assertTrue("midway $midway", midway > 0f && midway < 1f)
        rule.mainClock.advanceTimeBy(2_000)
        assertEquals(1f, rule.onNodeWithTag(TAG).progress(), 0.001f)
    }

    /** Plan 023: at the slow speed the check is in place before Link's 700 ms pause ends and Syncing opens. */
    @Test
    fun doneIsInPlaceBeforeSyncingOpens() {
        rule.mainClock.autoAdvance = false
        rule.setContent {
            ZapTheme(source = SchemeSource.Preview) { ZapStatusIndicator(ZapStatus.Done, Modifier.testTag(TAG)) }
        }
        rule.mainClock.advanceTimeBy(LINKED_PAUSE)
        assertEquals(1f, rule.onNodeWithTag(TAG).progress(), 0.01f)
    }

    @Test
    fun reducedMotionGrantsAtOnce() {
        setAnimatorScale(0f)
        rule.mainClock.autoAdvance = false
        var granted by mutableStateOf(false)
        rule.setContent {
            ZapTheme(source = SchemeSource.Preview) {
                ZapGrantBadge(granted, HeroShape.Clover4, ZapIcons.Notifications, Modifier.testTag(TAG))
            }
        }
        rule.mainClock.advanceTimeBy(FRAME * 2)
        assertEquals(0f, rule.onNodeWithTag(TAG).progress(), 0.001f)
        granted = true
        Snapshot.sendApplyNotifications()
        rule.mainClock.advanceTimeBy(FRAME * 2)
        assertEquals(1f, rule.onNodeWithTag(TAG).progress(), 0.001f)
    }

    @Test
    fun statusIndicatorImages() {
        setAnimatorScale(0f)
        rule.captureZap("StatusMorph", both, widthDp = 260) {
            val warning = MaterialTheme.colorScheme.error
            Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                ZapStatusIndicator(ZapStatus.Icon(ZapIcons.WifiOff, MaterialTheme.colorScheme.onSurfaceVariant))
                ZapStatusIndicator(ZapStatus.Icon(ZapIcons.Error, warning))
                ZapStatusIndicator(ZapStatus.Done)
            }
        }
    }

    @Test
    fun grantBadgeImages() {
        setAnimatorScale(0f)
        rule.captureZap("GrantBadge", both, widthDp = 200) {
            Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                ZapGrantBadge(false, HeroShape.Clover4, ZapIcons.Notifications)
                ZapGrantBadge(false, HeroShape.Sunny, ZapIcons.BatteryChargingFull)
                ZapGrantBadge(true, HeroShape.Sunny, ZapIcons.BatteryChargingFull)
            }
        }
    }

    private companion object {
        const val TAG = "status"
        const val FRAME = 16L

        /** `LinkViewModel.LINKED_PAUSE_MILLIS`. */
        const val LINKED_PAUSE = 700L
    }
}
