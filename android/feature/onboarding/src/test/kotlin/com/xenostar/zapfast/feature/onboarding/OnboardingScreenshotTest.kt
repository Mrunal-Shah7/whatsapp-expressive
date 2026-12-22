package com.xenostar.zapfast.feature.onboarding

import android.content.Context
import android.os.Looper
import android.provider.Settings
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.xenostar.zapfast.core.designsystem.theme.ThemeMode
import com.xenostar.zapfast.core.designsystem.theme.ThemePrefs
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme
import com.xenostar.zapfast.core.testing.RaisedViolet
import com.xenostar.zapfast.core.testing.Variant
import com.xenostar.zapfast.core.testing.captureScreen
import com.xenostar.zapfast.core.testing.zapRoborazziOptions
import com.xenostar.zapfast.feature.onboarding.link.COUNTRIES
import com.xenostar.zapfast.feature.onboarding.link.LinkActions
import com.xenostar.zapfast.feature.onboarding.link.LinkScreen
import com.xenostar.zapfast.feature.onboarding.link.LinkStatusLine
import com.xenostar.zapfast.feature.onboarding.link.LinkTab
import com.xenostar.zapfast.feature.onboarding.link.LinkUiState
import com.xenostar.zapfast.feature.onboarding.link.ShownCode
import com.xenostar.zapfast.feature.onboarding.link.ShownQr
import com.xenostar.zapfast.feature.onboarding.permissions.CardState
import com.xenostar.zapfast.feature.onboarding.permissions.PermissionsScreen
import com.xenostar.zapfast.feature.onboarding.sync.SyncUiState
import com.xenostar.zapfast.feature.onboarding.sync.SyncingScreen
import com.xenostar.zapfast.feature.onboarding.welcome.WelcomeScreen
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

private val all = setOf(Variant.Dark, Variant.Light, Variant.Amoled, Variant.DarkLargeFont)

/**
 * AC-17, AC-18 (spec 007): each screen at 390 × 844 dp with the mocks' fake data (DESIGN §12): the US number with
 * "+1", the code K7QX29MD, a fake QR payload, 62%. Decorative motion is off, so each image is the screen at rest.
 */
@RunWith(AndroidJUnit4::class)
class OnboardingScreenshotTest {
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

    private val link =
        LinkUiState(
            country = COUNTRIES[1],
            number = "4155550132",
            code = ShownCode("K7QX29MD", 52),
            qr = ShownQr("zapfast-screenshot-fixture", 14),
            status = LinkStatusLine.Waiting,
            ready = true
        )

    @Test
    fun welcome() = rule.captureScreen("Welcome", all) { WelcomeScreen(checked = true, {}, {}) }

    @Test
    fun permissions() = rule.captureScreen("Permissions", all) {
        PermissionsScreen(CardState.Allowed, CardState.Ask, {}, {}, {}, {}, {})
    }

    @Test
    fun linkCode() = rule.captureScreen("LinkCode", all) { LinkScreen(link, LinkActions()) }

    @Test
    fun linkQr() = rule.captureScreen("LinkQR", all) { LinkScreen(link.copy(tab = LinkTab.Qr), LinkActions()) }

    /** AC-6 (spec 024): each card's line at high contrast, in the app's own colours. */
    @Test
    fun welcomeRaised() =
        rule.captureScreen("WelcomeRaised", source = RaisedViolet) { WelcomeScreen(checked = true, {}, {}) }

    @Test
    fun permissionsRaised() = rule.captureScreen("PermissionsRaised", source = RaisedViolet) {
        PermissionsScreen(CardState.Allowed, CardState.Ask, {}, {}, {}, {}, {})
    }

    @Test
    fun linkCodeRaised() =
        rule.captureScreen("LinkCodeRaised", source = RaisedViolet) { LinkScreen(link, LinkActions()) }

    @Test
    fun linkWaitingRaised() = rule.captureScreen("LinkWaitingRaised", source = RaisedViolet) {
        LinkScreen(link.copy(tab = LinkTab.Qr, qr = null), LinkActions())
    }

    /** The open country list is a window of its own, so it has its own image. */
    @OptIn(ExperimentalRoborazziApi::class)
    @Test
    fun countriesRaised() {
        rule.setContent {
            ZapTheme(ThemePrefs(ThemeMode.Dark), RaisedViolet) { LinkScreen(link.copy(code = null), LinkActions()) }
        }
        rule.onNodeWithText("+1").performClick()
        rule.waitForIdle()
        captureScreenRoboImage("src/test/snapshots/CountriesRaised-dark.png", zapRoborazziOptions)
    }

    @Test
    fun syncingRaised() = rule.captureScreen("SyncingRaised", source = RaisedViolet) {
        SyncingScreen(SyncUiState(number = "+1 4155550132", percent = 62), {})
    }

    @Test
    fun syncing() = rule.captureScreen("Syncing", all) {
        SyncingScreen(SyncUiState(number = "+1 4155550132", percent = 62), {})
    }
}
