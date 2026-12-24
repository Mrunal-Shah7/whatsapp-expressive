package com.xenostar.zapfast.feature.onboarding

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.designsystem.theme.SchemeSource
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme
import com.xenostar.zapfast.core.testing.RecordingHaptics
import com.xenostar.zapfast.feature.onboarding.link.COUNTRIES
import com.xenostar.zapfast.feature.onboarding.link.LinkActions
import com.xenostar.zapfast.feature.onboarding.link.LinkScreen
import com.xenostar.zapfast.feature.onboarding.link.LinkStatusLine
import com.xenostar.zapfast.feature.onboarding.link.LinkTab
import com.xenostar.zapfast.feature.onboarding.link.LinkUiState
import com.xenostar.zapfast.feature.onboarding.link.ShownCode
import com.xenostar.zapfast.feature.onboarding.permissions.CardState
import com.xenostar.zapfast.feature.onboarding.permissions.PermissionsScreen
import com.xenostar.zapfast.feature.onboarding.sync.SyncUiState
import com.xenostar.zapfast.feature.onboarding.sync.SyncingScreen
import com.xenostar.zapfast.feature.onboarding.welcome.WelcomeScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Pixels in a dp in these tests. */
private const val DENSITY = 2f

/**
 * AC-1 (spec 027): each button of these screens has DESIGN's height and changes its corners under a finger. The corners
 * themselves and their speed are `core:designsystem`'s `ButtonsTest`.
 */
@RunWith(AndroidJUnit4::class)
class ButtonsUsedTest {
    @get:Rule
    val rule = createComposeRule()

    private val haptics = RecordingHaptics()
    private val link =
        LinkUiState(country = COUNTRIES[1], number = "4155550132", status = LinkStatusLine.Waiting, ready = true)

    private fun show(screen: @Composable () -> Unit) {
        rule.mainClock.autoAdvance = false
        rule.setContent {
            ZapTheme(source = SchemeSource.Preview) {
                CompositionLocalProvider(LocalHapticFeedback provides haptics, content = screen)
            }
        }
        frames(5)
    }

    private fun frames(count: Int) = repeat(count) {
        Snapshot.sendApplyNotifications()
        rule.mainClock.advanceTimeByFrame()
    }

    private fun button(name: String) = rule.onNode(hasClickAction() and (hasText(name) or hasContentDescription(name)))

    /** A pixel that a full or 32 dp corner leaves out, and a pressed one does not. */
    private fun SemanticsNodeInteraction.corner(): Color {
        val image = captureToImage().toPixelMap()
        return image[image.height / 8, image.height / 8]
    }

    /** A button without a fill shows only its ripple, which these images leave out: its height is what can be seen. */
    private fun isThere(name: String, height: Int) =
        assertEquals(name, height.toFloat(), button(name).fetchSemanticsNode().size.height / DENSITY, 0f)

    private fun answers(name: String, height: Int) {
        val button = button(name)
        isThere(name, height)
        val rest = button.corner()
        button.performTouchInput { down(center) }
        frames(60)
        assertNotEquals("$name, held", rest, button.corner())
        button.performTouchInput { moveTo(Offset(center.x, -400f)) }
        button.performTouchInput { up() }
        frames(90)
        assertEquals("$name, slid off", rest, button.corner())
        assertTrue("$name has no haptic of its own", haptics.played.isEmpty())
    }

    @Test
    fun welcome() {
        show { WelcomeScreen(checked = true, {}, {}) }
        answers("Get started", height = 64)
    }

    /** AC-6: the screen's large shape, by how far it is on the way to a circle, which `core:designsystem` notes. */
    private fun largeShape(): Float {
        val noted = SemanticsMatcher("a hero shape") { node -> node.config.any { it.key.name == "ZapMorphProgress" } }
        return rule.onNode(noted).fetchSemanticsNode().config.first { it.key.name == "ZapMorphProgress" }.value as Float
    }

    private fun shapeAnswers(dpFromTop: Int) {
        assertEquals(0f, largeShape(), 0f)
        rule.onRoot().performTouchInput { down(Offset(centerX, dpFromTop * DENSITY)) }
        frames(60)
        assertEquals("a circle", 1f, largeShape(), 0.01f)
        rule.onRoot().performTouchInput { up() }
        frames(90)
        assertEquals(0f, largeShape(), 0f)
        assertTrue("no haptic", haptics.played.isEmpty())
    }

    @Test
    fun theLargeShapeOnWelcome() {
        show { WelcomeScreen(checked = true, {}, {}) }
        shapeAnswers(dpFromTop = 169)
    }

    @Test
    fun theLargeShapeOnYoureLinked() {
        show { SyncingScreen(SyncUiState(percent = 62), {}) }
        shapeAnswers(dpFromTop = 196)
    }

    @Test
    fun aDisabledButtonStays() {
        show { WelcomeScreen(checked = false, {}, {}) }
        val button = button("Get started")
        val rest = button.corner()
        button.performTouchInput { down(center) }
        frames(60)
        assertEquals(rest, button.corner())
        button.performTouchInput { up() }
    }

    @Test
    fun permissions() {
        show { PermissionsScreen(CardState.Allowed, CardState.Ask, {}, {}, {}, {}, {}) }
        answers("Allow", height = 40)
        isThere("Not now", height = 40)
        isThere("Back", height = 48)
        answers("Continue", height = 64)
    }

    @Test
    fun permissionsRefused() {
        show { PermissionsScreen(CardState.OpenSettings, CardState.Declined, {}, {}, {}, {}, {}) }
        answers("Open settings", height = 40)
        answers("Allow", height = 40)
    }

    @Test
    fun linkWithoutACode() {
        show { LinkScreen(link, LinkActions()) }
        answers("Get code", height = 56)
    }

    @Test
    fun linkWithACode() {
        show { LinkScreen(link.copy(code = ShownCode("K7QX29MD", 52)), LinkActions()) }
        answers("Copy code", height = 48)
    }

    @Test
    fun linkWithAnExpiredCode() {
        show { LinkScreen(link.copy(codeExpired = true), LinkActions()) }
        answers("Get a new code", height = 40)
    }

    @Test
    fun theQrTab() {
        show { LinkScreen(link.copy(tab = LinkTab.Qr), LinkActions()) }
        // It is the last thing on a page that is longer than the screen.
        rule.onRoot().performTouchInput {
            down(center)
            repeat(4) { moveBy(Offset(0f, -100f)) }
            up()
        }
        frames(90)
        answers("Use a pairing code instead", height = 64)
    }

    @Test
    fun syncing() {
        show { SyncingScreen(SyncUiState(percent = 62), {}) }
        answers("Open chats", height = 64)
    }
}
