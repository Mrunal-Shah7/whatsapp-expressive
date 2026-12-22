package com.xenostar.zapfast.core.testing

import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import com.xenostar.zapfast.core.designsystem.theme.SchemeSource
import com.xenostar.zapfast.core.designsystem.theme.ThemeMode
import com.xenostar.zapfast.core.designsystem.theme.ThemePrefs
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme

private const val CAPTURE_TAG = "zap-capture"
private const val LARGE_FONT_SCALE = 2f

/** The comparison every image uses. */
val zapRoborazziOptions = RoborazziOptions()

/**
 * Records (or, under `verifyRoborazziDebug`, compares) `src/test/snapshots/<name>-<variant>.png` for each variant, with
 * [content] drawn [widthDp] wide (and [heightDp] tall, or as tall as it needs) inside `ZapTheme` with DESIGN §3.3's
 * preview scheme, or with the colours of [source]. [before] runs before each capture, to put the content in a state (a
 * press, a drag). All variants share one composition, so a [before] that leaves a pointer down can record only one
 * variant per call.
 */
// One parameter per thing a capture can vary; grouping them in a class would only move the list.
@Suppress("LongParameterList")
fun ComposeContentTestRule.captureZap(
    name: String,
    variants: Set<Variant>,
    widthDp: Int = 390,
    heightDp: Int? = null,
    source: SchemeSource = SchemeSource.Preview,
    before: ComposeContentTestRule.() -> Unit = {},
    content: @Composable () -> Unit
) {
    val ordered = Variant.entries.filter { it in variants }
    require(ordered.isNotEmpty()) { "no variant to record" }
    var current by mutableStateOf(ordered.first())
    setContent {
        val variant = current
        val density = LocalDensity.current
        CompositionLocalProvider(
            LocalLayoutDirection provides if (variant == Variant.DarkRtl) LayoutDirection.Rtl else LayoutDirection.Ltr,
            LocalDensity provides
                if (variant == Variant.DarkLargeFont) Density(density.density, LARGE_FONT_SCALE) else density
        ) {
            val prefs =
                ThemePrefs(
                    mode = if (variant == Variant.Light) ThemeMode.Light else ThemeMode.Dark,
                    amoled = variant == Variant.Amoled
                )
            ZapTheme(prefs, source) {
                // A Surface, so text and icons get the scheme's content colour as on a real screen.
                Surface(
                    Modifier
                        .testTag(CAPTURE_TAG)
                        .width(widthDp.dp)
                        .then(if (heightDp != null) Modifier.height(heightDp.dp) else Modifier.wrapContentHeight()),
                    color = MaterialTheme.colorScheme.background
                ) { content() }
            }
        }
    }
    for (variant in ordered) {
        current = variant
        waitForIdle()
        before()
        onNodeWithTag(
            CAPTURE_TAG
        ).captureRoboImage("src/test/snapshots/$name-${variant.suffix}.png", zapRoborazziOptions)
    }
}

/** A whole screen at the design's 390 × 844 dp (DESIGN §13), in dark and light unless told otherwise. */
fun ComposeContentTestRule.captureScreen(
    name: String,
    variants: Set<Variant> = setOf(Variant.Dark, Variant.Light),
    source: SchemeSource = SchemeSource.Preview,
    before: ComposeContentTestRule.() -> Unit = {},
    content: @Composable () -> Unit
) = captureZap(name, variants, widthDp = 390, heightDp = 844, source = source, before = before, content = content)

/** The app's own colours at high contrast (change 024), from the violet of the owner's phone, whatever the machine. */
val RaisedViolet: SchemeSource = SchemeSource.Fixed(0xFF7A6BC1.toInt(), 1.0)
