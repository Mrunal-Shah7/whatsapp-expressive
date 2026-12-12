package com.xenostar.zapfast.shell

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.designsystem.generated.ZapIcons
import com.xenostar.zapfast.core.testing.captureScreen
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** AC-6 (spec 015): the three destinations that come later, in dark and light. */
@RunWith(AndroidJUnit4::class)
class PlaceholderScreenshotTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun updates() = rule.captureScreen("Updates") {
        PlaceholderDestination("Updates", ZapIcons.DonutLarge, "Updates will live here.")
    }

    @Test
    fun calls() = rule.captureScreen("Calls") {
        PlaceholderDestination("Calls", ZapIcons.Call, "Your calls will live here.")
    }

    @Test
    fun settings() = rule.captureScreen("Settings") {
        PlaceholderDestination("Settings", ZapIcons.Settings, "Settings will live here.")
    }
}
