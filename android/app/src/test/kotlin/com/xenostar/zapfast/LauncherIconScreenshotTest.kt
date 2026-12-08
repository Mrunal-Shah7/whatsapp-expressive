package com.xenostar.zapfast

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.testing.Variant
import com.xenostar.zapfast.core.testing.captureZap
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The launcher icon as launchers show it (change 008, AC-13): the 108 dp adaptive layers seen through a 72 dp mask,
 * round and rounded-square, and the themed (monochrome) icon tinted by the scheme. For the owner's approval (spec
 * question 2); the device check is the owner's.
 */
@RunWith(AndroidJUnit4::class)
class LauncherIconScreenshotTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun launcherIcon() = rule.captureZap("LauncherIcon", setOf(Variant.Dark, Variant.Light), widthDp = 280) {
        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Masked(CircleShape) { FullColour() }
            Masked(RoundedCornerShape(30)) { FullColour() }
            Masked(CircleShape) { Themed() }
        }
    }
}

@Composable
private fun Masked(shape: Shape, layers: @Composable () -> Unit) {
    Box(Modifier.size(72.dp).clip(shape), contentAlignment = Alignment.Center) { layers() }
}

@Composable
private fun FullColour() {
    Box(Modifier.requiredSize(108.dp).background(colorResource(R.color.ic_launcher_background))) {
        Image(painterResource(R.drawable.ic_launcher_foreground), null, Modifier.requiredSize(108.dp))
    }
}

@Composable
private fun Themed() {
    Box(Modifier.requiredSize(108.dp).background(MaterialTheme.colorScheme.primaryContainer)) {
        Image(
            painterResource(R.drawable.ic_launcher_monochrome),
            null,
            Modifier.requiredSize(108.dp),
            colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.onPrimaryContainer)
        )
    }
}
