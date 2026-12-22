package com.xenostar.zapfast.core.designsystem.component

import android.content.Context
import android.os.Looper
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.designsystem.generated.ZapIcons
import com.xenostar.zapfast.core.testing.Variant
import com.xenostar.zapfast.core.testing.captureZap
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

private val both = setOf(Variant.Dark, Variant.Light)

/** Change 016: the conversation's chips, the history row, the quote block, the ticks and the disabled composer. */
@RunWith(AndroidJUnit4::class)
class ConversationChipsScreenshots {
    @get:Rule
    val rule = androidx.compose.ui.test.junit4.createComposeRule()

    private val resolver get() = ApplicationProvider.getApplicationContext<Context>().contentResolver

    // Reduced motion, so the typing dots rest: they animate for ever otherwise, and the test never idles.
    private fun setAnimatorScale(scale: Float) {
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, scale)
        resolver.notifyChange(Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE), null)
        shadowOf(Looper.getMainLooper()).idle()
    }

    @Before
    fun still() = setAnimatorScale(0f)

    @After
    fun restore() = setAnimatorScale(1f)

    @Test
    fun chips() = rule.captureZap("ConversationChips", both + Variant.DarkLargeFont) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            DatePill("Today")
            SystemChip(
                "Missed voice call · 12:40",
                icon = ZapIcons.PhoneMissed,
                iconTint = MaterialTheme.colorScheme.error
            )
            SystemChip("Jonas changed the disappearing messages setting to 7 days", icon = ZapIcons.Timer)
            UnreadDivider("3 unread messages")
            HistoryRow("Loading older messages from your phone…", loading = true)
            HistoryRow("Couldn't get older messages. Your phone may be offline.", action = "Try again")
            QuoteBlock("Maya Rodriguez", "Did you see the trail conditions update?")
            TypingBubble(avatar = { ShapeAvatar("jonas", "Jonas Weber", 32.dp) })
        }
    }

    @Test
    fun ticks() = rule.captureZap("BubbleTicks", both) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            MessageTicks.entries.forEach { BubbleMeta("12:40", ticks = it) }
        }
    }

    @Test
    fun composerDisabled() = rule.captureZap("Composer-disabled", both) {
        ComposerPill(TextFieldValue(""), {}, {}, {}, {}, enabled = false) {
            MorphingActionButton(hasText = false, onSend = { true }, enabled = false)
        }
    }
}
