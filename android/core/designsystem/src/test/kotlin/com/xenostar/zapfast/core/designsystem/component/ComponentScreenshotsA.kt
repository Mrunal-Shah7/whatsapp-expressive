package com.xenostar.zapfast.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.designsystem.generated.ZapIcons
import com.xenostar.zapfast.core.designsystem.icons.painter
import com.xenostar.zapfast.core.testing.Variant
import com.xenostar.zapfast.core.testing.captureZap
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private val both = setOf(Variant.Dark, Variant.Light)
private val all = setOf(Variant.Dark, Variant.Light, Variant.Amoled, Variant.DarkLargeFont)

/** AC-16 (spec 005): the nav bar, banner, ongoing card, empty state and reaction pill, with DESIGN §12's sample data. */
@RunWith(AndroidJUnit4::class)
class ComponentScreenshotsA {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun navBarDefault() = rule.captureZap("NavBar", all) { ZapNavBar(sampleNavItems, 0, {}) }

    @Test
    fun navBarUpdates() = rule.captureZap("NavBar-updates", both) { ZapNavBar(sampleNavItems, 1, {}) }

    @Test
    fun navBarCalls() = rule.captureZap("NavBar-calls", both) { ZapNavBar(sampleNavItems, 2, {}) }

    @Test
    fun navBarSettings() = rule.captureZap("NavBar-settings", both) { ZapNavBar(sampleNavItems, 3, {}) }

    @Test
    fun navBarHidden() = rule.captureZap("NavBar-hidden", both) {
        Box(Modifier.size(390.dp, 112.dp)) {
            ZapNavBar(sampleNavItems, 0, {}, state = ZapNavBarState(initiallyHidden = true))
        }
    }

    @Test
    fun bannerOffline() = rule.captureZap("Banner", all) {
        ConnectionBanner(
            visible = true,
            text = "You’re offline. Messages you send will go out when you reconnect.",
            modifier = Modifier.padding(16.dp),
            icon = ZapIcons.CloudOff
        )
    }

    @Test
    fun bannerLoading() = rule.captureZap("Banner-loading", both) {
        ConnectionBanner(
            visible = true,
            text = "Waiting for network…",
            modifier = Modifier.padding(16.dp),
            loading = true
        )
    }

    @Test
    fun ongoingCard() = rule.captureZap("OngoingCard", all) {
        FloatingOngoingCard(
            title = "Maya Rodriguez",
            subtitle = "Voice message · 0:42",
            modifier = Modifier.padding(16.dp),
            leading = { ShapeAvatar("maya", "Maya Rodriguez", 40.dp) },
            trailing = {
                IconButton(onClick = {}) { Icon(ZapIcons.PlayArrow.painter(filled = true), "Play") }
                IconButton(onClick = {}) { Icon(ZapIcons.Close.painter(), "Close") }
            }
        )
    }

    @Test
    fun emptyStateWithButton() = rule.captureZap("EmptyState", all) {
        EmptyState(
            ZapIcons.DoneAll,
            "All caught up",
            "No unread chats right now",
            Modifier.padding(vertical = 24.dp),
            actionLabel = "Show all chats"
        )
    }

    @Test
    fun emptyStateWithoutButton() = rule.captureZap("EmptyState-nobutton", both) {
        EmptyState(
            ZapIcons.DoneAll,
            "All caught up",
            "No unread chats right now",
            Modifier.padding(vertical = 24.dp)
        )
    }

    @Test
    fun reactionPills() = rule.captureZap("ReactionPill", all) {
        Column(Modifier.padding(16.dp)) {
            ReactionPill(listOf("❤️"), "1")
            ReactionPill(listOf("❤️", "👍", "😂"), "7", Modifier.padding(top = 8.dp))
        }
    }
}
