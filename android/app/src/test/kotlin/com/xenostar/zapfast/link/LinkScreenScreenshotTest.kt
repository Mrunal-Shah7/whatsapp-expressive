package com.xenostar.zapfast.link

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.R
import com.xenostar.zapfast.core.testing.captureScreen
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The link screen on ZapTheme, in dark and light (AC-21, spec 005): a screen test needs nothing but the call. */
@RunWith(AndroidJUnit4::class)
class LinkScreenScreenshotTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun notLinked() = rule.captureScreen("LinkScreen") {
        LinkScreen(LinkUiState(StatusLine(R.string.status_not_linked)), {}, {})
    }
}
