package com.xenostar.zapfast.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.designsystem.shape.BubblePosition
import com.xenostar.zapfast.core.testing.Variant
import com.xenostar.zapfast.core.testing.captureZap
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@Composable
private fun Conversation(doodle: Boolean) {
    DoodleBackground(enabled = doodle, offsetY = { 0f }, modifier = Modifier.fillMaxSize()) {
        Column(Modifier.padding(vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            MessageBubble(false, BubblePosition.Single, meta = { BubbleMeta("12:31") }) {
                Text("trails.example.org/eagle-ridge")
            }
            MessageBubble(true, BubblePosition.Single, meta = { BubbleMeta("12:41", ticks = MessageTicks.Read) }) {
                Text("The view from last time")
            }
            MessageBubble(false, BubblePosition.Single, meta = { BubbleMeta("12:48") }) {
                Text("Sounds great, see you at 7 at the trailhead")
            }
        }
    }
}

/** AC-18 (spec 005): the doodle in dark, light and AMOLED, and turned off. The owner approves the artwork. */
@RunWith(AndroidJUnit4::class)
class DoodleScreenshots {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun doodleOn() = rule.captureZap("Doodle", setOf(Variant.Dark, Variant.Light, Variant.Amoled), heightDp = 520) {
        Conversation(doodle = true)
    }

    @Test
    fun doodleOff() = rule.captureZap("Doodle-off", setOf(Variant.Dark, Variant.Light), heightDp = 520) {
        Conversation(doodle = false)
    }
}
