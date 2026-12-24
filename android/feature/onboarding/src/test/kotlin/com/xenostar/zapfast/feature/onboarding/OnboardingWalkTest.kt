package com.xenostar.zapfast.feature.onboarding

import android.os.Looper
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.designsystem.theme.SchemeSource
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme
import com.xenostar.zapfast.core.model.CoreState
import com.xenostar.zapfast.core.model.LinkStatus
import com.xenostar.zapfast.core.model.PairingCode
import com.xenostar.zapfast.core.model.PairingQr
import com.xenostar.zapfast.core.model.SyncState
import com.xenostar.zapfast.core.testing.FakeAcknowledgmentStore
import com.xenostar.zapfast.core.testing.FakeConnectionStarter
import com.xenostar.zapfast.core.testing.FakeLinkRepository
import com.xenostar.zapfast.core.testing.FakeLinkedStore
import com.xenostar.zapfast.core.testing.RecordingHaptics
import com.xenostar.zapfast.feature.onboarding.link.EnteredCountry
import com.xenostar.zapfast.feature.onboarding.link.LinkRoute
import com.xenostar.zapfast.feature.onboarding.link.LinkViewModel
import com.xenostar.zapfast.feature.onboarding.permissions.PermissionsRoute
import com.xenostar.zapfast.feature.onboarding.sync.SyncingRoute
import com.xenostar.zapfast.feature.onboarding.sync.SyncingViewModel
import com.xenostar.zapfast.feature.onboarding.welcome.WelcomeRoute
import com.xenostar.zapfast.feature.onboarding.welcome.WelcomeViewModel
import java.time.Duration
import kotlin.time.Duration.Companion.seconds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

/**
 * AC-16 (spec 027): from Welcome to the chats with the real screens, routes and view models, on a made-up connection.
 * What leaves the screens (the service's start, code requests, brightness, haptics) is written down in its order and
 * compared as a whole, so a change to how the screens look cannot change how linking works unseen.
 */
@RunWith(AndroidJUnit4::class)
class OnboardingWalkTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val acknowledgment = FakeAcknowledgmentStore()
    private val linked = FakeLinkedStore()
    private val starter = FakeConnectionStarter()
    private val repository = FakeLinkRepository()
    private val entered = EnteredCountry()
    private val haptics = RecordingHaptics()
    private val onboarding by lazy { OnboardingViewModel(acknowledgment, linked) }

    /** What the screens asked for, in its order. */
    private val journal = mutableListOf<String>()
    private var bright = false
    private var tapsOnTheChats = 0

    private fun note() {
        repeat(starter.starts) { journal += "start" }
        starter.starts = 0
        repository.requested.forEach { journal += "request $it" }
        repository.requested.clear()
        haptics.played.forEach { journal += "haptic $it" }
        haptics.played.clear()
        val now =
            rule.activity.window.attributes.screenBrightness == WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_FULL
        if (now != bright) journal += if (now) "bright" else "dim"
        bright = now
    }

    /** The app's own screens; only Hilt's part, making the view models, is done here. */
    @Composable
    private fun Screens() = ZapTheme(source = SchemeSource.Preview) {
        CompositionLocalProvider(LocalHapticFeedback provides haptics) {
            val stack = onboarding.backStack ?: return@CompositionLocalProvider
            OnboardingScreens(
                stack,
                onBack = { onboarding.back() },
                welcome = {
                    WelcomeRoute(onboarding::navigate, viewModel { WelcomeViewModel(acknowledgment, starter) })
                },
                permissions = {
                    PermissionsRoute(onboarding::navigate, onBack = { onboarding.backFrom(PermissionsKey) })
                },
                link = {
                    LinkRoute(
                        onboarding::navigate,
                        onBack = { onboarding.backFrom(LinkKey) },
                        viewModel = viewModel { LinkViewModel(repository, entered) }
                    )
                },
                syncing = { SyncingRoute(onboarding::navigate, viewModel { SyncingViewModel(repository, entered) }) },
                main = {
                    Box(Modifier.fillMaxSize().clickable { tapsOnTheChats++ }) { Text("The chats") }
                }
            )
        }
    }

    /** Welcome breathes for ever, so nothing here waits for rest: frames are counted, on both clocks. */
    private fun frames(count: Int) = repeat(count) {
        Snapshot.sendApplyNotifications()
        rule.mainClock.advanceTimeByFrame()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(16))
        note()
    }

    /** Long enough for any move between two screens, and for the 0.7 s with the check. */
    private fun settle() = frames(120)

    private fun show() {
        rule.mainClock.autoAdvance = false
        rule.setContent { Screens() }
        settle()
    }

    private fun tap(text: String) {
        rule.onNodeWithText(text).performClick()
        settle()
    }

    private fun there(text: String) =
        assertTrue("\"$text\" is not there", rule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty())

    private fun core(link: LinkStatus) {
        repository.state.value = CoreState.Running(link)
        settle()
    }

    private fun unlinked(qr: String, code: String? = null) =
        LinkStatus.Unlinked(qr = PairingQr(qr, 20.seconds), code = code?.let { PairingCode(it, 180.seconds) })

    private fun toLink() {
        there("ZapFast")
        tap("I understand the risk")
        tap("Get started")
        there("Stay connected")
        tap("Continue")
        there("Link your account")
        core(unlinked("qr-1"))
        there("Waiting for your phone…")
    }

    private fun linkedToTheChats() {
        core(LinkStatus.Connected)
        there("You're linked")
        repository.sync.value = SyncState(running = true, percent = 62)
        settle()
        there("62%")
        repository.sync.value = SyncState(running = false, percent = 62)
        settle()
        there("Recent chats synced")
        linked.linked.value = true
        tap("Open chats")
        there("The chats")
    }

    @Test
    fun byCodeWithOneRenewal() {
        show()
        toLink()
        rule.onNodeWithText("Phone number on WhatsApp").performTextInput("5550001111")
        frames(5)
        tap("Get code")
        core(unlinked("qr-1", "K7QX29MD"))
        there("K7QX-29MD")
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(180))
        settle()
        core(unlinked("qr-2", "ABCD2345"))
        there("ABCD-2345")
        rule.onNodeWithContentDescription("Copy code").performClick()
        settle()
        linkedToTheChats()
        assertEquals(
            listOf(
                "haptic ToggleOn",
                "start",
                "request 915550001111",
                "request 915550001111",
                // Copied, linked, synced.
                "haptic Confirm",
                "haptic Confirm",
                "haptic Confirm"
            ),
            journal
        )
    }

    @Test
    fun byTheQrCode() {
        show()
        toLink()
        tap("QR code")
        core(unlinked("qr-2"))
        linkedToTheChats()
        assertEquals(
            listOf(
                "haptic ToggleOn",
                "start",
                "haptic SegmentTick",
                "bright",
                "haptic Confirm",
                "dim",
                "haptic Confirm"
            ),
            journal
        )
    }

    /** AC-5: the same place tapped twice, 80 ms apart, on the real screens: one step each time. */
    @Test
    fun aDoubleTapIsOneStep() {
        fun twice(name: String) {
            val node = rule.onNode(hasClickAction() and (hasText(name) or hasContentDescription(name)))
            val place = node.fetchSemanticsNode().boundsInRoot.center
            repeat(2) {
                rule.onRoot().performTouchInput { click(place) }
                frames(5)
            }
            settle()
        }
        show()
        tap("I understand the risk")
        twice("Get started")
        assertEquals(listOf(WelcomeKey, PermissionsKey), onboarding.backStack?.toList())
        twice("Continue")
        assertEquals(listOf(WelcomeKey, PermissionsKey, LinkKey), onboarding.backStack?.toList())
        twice("Back")
        assertEquals(listOf(WelcomeKey, PermissionsKey), onboarding.backStack?.toList())
        tap("Continue")
        core(unlinked("qr-1"))
        core(LinkStatus.Connected)
        twice("Open chats")
        assertEquals(listOf(MainKey), onboarding.backStack?.toList())
        assertEquals("nothing on the chats took the second tap", 0, tapsOnTheChats)
    }

    /**
     * The screens are made anew while "You're linked" comes; the link is lost later: Link starts from the beginning.
     */
    @Test
    fun aLostLinkAsksAnewAfterARestart() {
        val restorer = StateRestorationTester(rule)
        rule.mainClock.autoAdvance = false
        restorer.setContent { Screens() }
        settle()
        toLink()
        repository.state.value = CoreState.Running(LinkStatus.Connected)
        frames(50)
        restorer.emulateSavedInstanceStateRestore()
        settle()
        there("You're linked")
        linked.linked.value = true
        tap("Open chats")
        there("The chats")
        repository.state.value = CoreState.Running(unlinked("qr-3"))
        linked.linked.value = false
        settle()
        there("Link your account")
        there("Waiting for your phone…")
    }
}
