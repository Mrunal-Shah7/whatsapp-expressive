package com.xenostar.zapfast.feature.onboarding

import android.Manifest
import android.app.Application
import android.content.ClipDescription
import android.content.ClipboardManager
import android.os.Looper
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.designsystem.theme.SchemeSource
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme
import com.xenostar.zapfast.core.model.CoreState
import com.xenostar.zapfast.core.model.LinkStatus
import com.xenostar.zapfast.core.model.PairingCode
import com.xenostar.zapfast.core.model.PairingQr
import com.xenostar.zapfast.core.model.SyncState
import com.xenostar.zapfast.core.testing.FakeLinkRepository
import com.xenostar.zapfast.core.testing.RecordingHaptics
import com.xenostar.zapfast.feature.onboarding.link.EnteredCountry
import com.xenostar.zapfast.feature.onboarding.link.LinkRoute
import com.xenostar.zapfast.feature.onboarding.link.LinkViewModel
import com.xenostar.zapfast.feature.onboarding.link.QrBrightness
import com.xenostar.zapfast.feature.onboarding.link.copyCode
import com.xenostar.zapfast.feature.onboarding.permissions.PermissionsRoute
import com.xenostar.zapfast.feature.onboarding.sync.SyncingRoute
import com.xenostar.zapfast.feature.onboarding.sync.SyncingViewModel
import com.xenostar.zapfast.feature.onboarding.welcome.WelcomeScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

/** The routes' Android parts (spec 007): AC-4, AC-9, AC-11, AC-16. Fake numbers and codes only. */
@RunWith(AndroidJUnit4::class)
class RoutesTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val app get() = ApplicationProvider.getApplicationContext<Application>()

    /** AC-9: the code goes on the clipboard marked sensitive, so Android's own preview hides it (API 33 and later). */
    @Test
    fun theCopiedCodeIsMarkedSensitive() {
        val toast = copyCode(app, "K7QX29MD")
        val clip = app.getSystemService(ClipboardManager::class.java).primaryClip!!
        assertEquals("K7QX29MD", clip.getItemAt(0).text.toString())
        assertTrue(clip.description.extras!!.getBoolean(ClipDescription.EXTRA_IS_SENSITIVE))
        assertFalse("Android shows its own confirmation from API 33", toast)
    }

    /** AC-11: full brightness while the QR shows, the previous value back after, and the screen never kept on. */
    @Test
    fun brightnessIsRaisedOnlyWhileTheQrShows() {
        var active by mutableStateOf(true)
        rule.setContent { QrBrightness(active) }
        val window = rule.activity.window
        rule.waitForIdle()
        assertEquals(WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_FULL, window.attributes.screenBrightness)
        assertEquals(0, window.attributes.flags and WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        active = false
        rule.waitForIdle()
        assertEquals(WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE, window.attributes.screenBrightness)
    }

    /** AC-4, AC-16: the cards are read again on resume, so a grant made in Android's settings shows on return. */
    @Test
    fun aResumeReadsThePermissionsAgain() {
        rule.setContent {
            ZapTheme(source = SchemeSource.Preview) { PermissionsRoute(navigate = {}, onBack = {}) }
        }
        rule.onNodeWithText("Needed to show messages and calls").assertExists()
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        rule.activityRule.scenario.moveToState(Lifecycle.State.STARTED)
        rule.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        rule.waitForIdle()
        assertEquals(1, rule.onAllNodesWithText("Allowed").fetchSemanticsNodes().size)
    }

    /** AC-6 (spec 023): Confirm plays once when linking succeeds, not again when the screen is recreated. */
    @Test
    fun linkingConfirmsOnce() {
        val haptics = RecordingHaptics()
        val repository = FakeLinkRepository()
        val viewModel = LinkViewModel(repository, EnteredCountry())
        var shown by mutableStateOf(true)
        rule.setContent {
            ZapTheme(source = SchemeSource.Preview) {
                CompositionLocalProvider(LocalHapticFeedback provides haptics) {
                    if (shown) LinkRoute(navigate = {}, onBack = {}, viewModel = viewModel)
                }
            }
        }
        repository.state.value = CoreState.Running(LinkStatus.Unlinked())
        rule.waitForIdle()
        assertEquals(emptyList<HapticFeedbackType>(), haptics.played)
        repository.state.value = CoreState.Running(LinkStatus.Connected)
        rule.waitForIdle()
        assertEquals(listOf(HapticFeedbackType.Confirm), haptics.played)
        shown = false
        rule.waitForIdle()
        shown = true
        rule.waitForIdle()
        assertEquals(listOf(HapticFeedbackType.Confirm), haptics.played)
    }

    /** Linking that succeeds while the owner is in WhatsApp does not vibrate there. */
    @Test
    fun linkingInTheBackgroundIsSilentUntilTheReturn() {
        val haptics = RecordingHaptics()
        val repository = FakeLinkRepository()
        val viewModel = LinkViewModel(repository, EnteredCountry())
        rule.setContent {
            ZapTheme(source = SchemeSource.Preview) {
                CompositionLocalProvider(LocalHapticFeedback provides haptics) {
                    LinkRoute(navigate = {}, onBack = {}, viewModel = viewModel)
                }
            }
        }
        repository.state.value = CoreState.Running(LinkStatus.Unlinked())
        rule.waitForIdle()
        rule.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        repository.state.value = CoreState.Running(LinkStatus.Connected)
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(emptyList<HapticFeedbackType>(), haptics.played)
        rule.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        rule.waitForIdle()
        assertEquals(listOf(HapticFeedbackType.Confirm), haptics.played)
    }

    /** AC-6 (spec 023): copying the code confirms once, and a recreated screen is silent. */
    @Test
    fun copyingConfirmsOnce() {
        val haptics = RecordingHaptics()
        val repository = FakeLinkRepository()
        val viewModel = LinkViewModel(repository, EnteredCountry())
        var shown by mutableStateOf(true)
        rule.setContent {
            ZapTheme(source = SchemeSource.Preview) {
                CompositionLocalProvider(LocalHapticFeedback provides haptics) {
                    if (shown) LinkRoute(navigate = {}, onBack = {}, viewModel = viewModel)
                }
            }
        }
        repository.state.value = CoreState.Running(LinkStatus.Unlinked(qr = PairingQr("qr", null)))
        viewModel.onNumber("5550001111")
        viewModel.onGetCode()
        repository.state.value = CoreState.Running(LinkStatus.Unlinked(code = PairingCode("K7QX29MD", null)))
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Copy code").performScrollTo().performClick()
        shown = false
        rule.waitForIdle()
        shown = true
        rule.waitForIdle()
        assertEquals(listOf(HapticFeedbackType.Confirm), haptics.played)
    }

    /** AC-12 (spec 027): felt on screen, not in another app, not on the way back, and not again on a new screen. */
    @Test
    fun theFirstSyncIsFeltWhileItIsWatched() {
        val haptics = RecordingHaptics()
        val repository = FakeLinkRepository()
        val viewModel = SyncingViewModel(repository, EnteredCountry())
        var shown by mutableStateOf(true)
        rule.mainClock.autoAdvance = false
        rule.setContent {
            ZapTheme(source = SchemeSource.Preview) {
                CompositionLocalProvider(LocalHapticFeedback provides haptics) {
                    if (shown) SyncingRoute(navigate = {}, viewModel = viewModel)
                }
            }
        }
        fun pass() = repeat(10) {
            Snapshot.sendApplyNotifications()
            shadowOf(Looper.getMainLooper()).idle()
            rule.mainClock.advanceTimeByFrame()
        }
        pass()
        repository.sync.value = SyncState(running = true, percent = 40)
        pass()
        assertEquals(emptyList<HapticFeedbackType>(), haptics.played)
        repository.sync.value = SyncState(running = false, percent = 40)
        pass()
        assertEquals(listOf(HapticFeedbackType.Confirm), haptics.played)
        shown = false
        pass()
        shown = true
        pass()
        assertEquals(listOf(HapticFeedbackType.Confirm), haptics.played)
    }

    @Test
    fun aSyncThatEndsInAnotherAppIsNotFelt() {
        val haptics = RecordingHaptics()
        val repository = FakeLinkRepository()
        val viewModel = SyncingViewModel(repository, EnteredCountry())
        rule.mainClock.autoAdvance = false
        rule.setContent {
            ZapTheme(source = SchemeSource.Preview) {
                CompositionLocalProvider(LocalHapticFeedback provides haptics) {
                    SyncingRoute(navigate = {}, viewModel = viewModel)
                }
            }
        }
        fun pass() = repeat(10) {
            Snapshot.sendApplyNotifications()
            shadowOf(Looper.getMainLooper()).idle()
            rule.mainClock.advanceTimeByFrame()
        }
        pass()
        repository.sync.value = SyncState(running = true, percent = 40)
        pass()
        rule.activityRule.scenario.moveToState(Lifecycle.State.STARTED)
        repository.sync.value = SyncState(running = false, percent = 40)
        pass()
        rule.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        pass()
        assertEquals(emptyList<HapticFeedbackType>(), haptics.played)
    }

    /** AC-13 (spec 027): the tick is felt, on and off. */
    @Test
    fun theRiskTickIsFelt() {
        val haptics = RecordingHaptics()
        var checked by mutableStateOf(false)
        rule.mainClock.autoAdvance = false
        rule.setContent {
            ZapTheme(source = SchemeSource.Preview) {
                CompositionLocalProvider(LocalHapticFeedback provides haptics) {
                    WelcomeScreen(checked, { checked = it }, {})
                }
            }
        }
        rule.onNodeWithText("I understand the risk").performClick()
        rule.mainClock.advanceTimeBy(100)
        assertEquals(listOf(HapticFeedbackType.ToggleOn), haptics.played)
        rule.onNodeWithText("I understand the risk").performClick()
        assertEquals(listOf(HapticFeedbackType.ToggleOn, HapticFeedbackType.ToggleOff), haptics.played)
    }

    /** AC-16: nothing typed is saved with the screen, so a restored Link starts with an empty number and no code. */
    @Test
    fun aRestoredLinkKeepsNoNumber() {
        val restorer = StateRestorationTester(rule)
        restorer.setContent {
            val viewModel = remember { LinkViewModel(FakeLinkRepository(), EnteredCountry()) }
            ZapTheme(source = SchemeSource.Preview) { LinkRoute(navigate = {}, onBack = {}, viewModel = viewModel) }
        }
        rule.onNodeWithText("Phone number on WhatsApp").performTextInput("5550001111")
        rule.onNodeWithText("5550001111").assertExists()
        restorer.emulateSavedInstanceStateRestore()
        assertEquals(0, rule.onAllNodesWithText("5550001111").fetchSemanticsNodes().size)
    }
}
