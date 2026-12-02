package com.xenostar.zapfast.core.designsystem.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.testing.Variant
import com.xenostar.zapfast.core.testing.captureZap
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The theme's colours and type in each look; the first image of the screenshot set-up (plan 005, step 3). */
@RunWith(AndroidJUnit4::class)
class ThemeSmokeScreenshotTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun theme() = rule.captureZap("ThemeSmoke", Variant.entries.toSet()) {
        Column(Modifier.padding(16.dp)) {
            Text("Chats", style = MaterialTheme.typography.titleLarge)
            Box(
                Modifier
                    .padding(top = 8.dp)
                    .size(120.dp, 48.dp)
                    .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(20.dp))
            )
        }
    }
}
