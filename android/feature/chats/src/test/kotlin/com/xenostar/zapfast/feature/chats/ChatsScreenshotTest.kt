package com.xenostar.zapfast.feature.chats

import android.content.Context
import android.os.Looper
import android.provider.Settings
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.designsystem.component.ZapNavBar
import com.xenostar.zapfast.core.designsystem.component.ZapNavItem
import com.xenostar.zapfast.core.designsystem.component.rememberZapLargeTitleBarState
import com.xenostar.zapfast.core.designsystem.generated.ZapIcons
import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.ContentKind
import com.xenostar.zapfast.core.model.Receipt
import com.xenostar.zapfast.core.testing.RaisedViolet
import com.xenostar.zapfast.core.testing.Variant
import com.xenostar.zapfast.core.testing.captureScreen
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

/**
 * AC-9, AC-10, AC-14, AC-16 to AC-18 (spec 015): Chats at 390 Ã— 844 dp with the mock's chats (DESIGN Â§12), beside
 * `docs/design/screens/Chats-*.png`. Decorative motion is off, so each image is the screen at rest.
 */
@RunWith(AndroidJUnit4::class)
class ChatsScreenshotTest {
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

    private val list = ChatsUiState(rows = sampleRows)

    @Test
    fun chats() =
        rule.captureScreen("Chats", setOf(Variant.Dark, Variant.Light, Variant.Amoled, Variant.DarkLargeFont)) {
            SampleChatsScreen(list)
        }

    /** AC-6 (spec 024): the app's own colours at high contrast, with the nav bar and its line. */
    @Test
    fun raised() = rule.captureScreen("ChatsRaised", source = RaisedViolet) {
        Box {
            SampleChatsScreen(list)
            val tabs = listOf(ZapNavItem(ZapIcons.Chat, "Chats"), ZapNavItem(ZapIcons.Settings, "Settings"))
            ZapNavBar(tabs, 0, {}, Modifier.align(Alignment.BottomCenter))
        }
    }

    @Test
    fun collapsed() = rule.captureScreen("ChatsCollapsed") {
        val bar = rememberZapLargeTitleBarState()
        SideEffect { bar.collapse() }
        SampleChatsScreen(list.copy(subtitle = ChatsSubtitle.Connecting), bar)
    }

    @Test
    fun connecting() = rule.captureScreen("ChatsConnecting") {
        SampleChatsScreen(list.copy(subtitle = ChatsSubtitle.Connecting))
    }

    @Test
    fun waiting() =
        rule.captureScreen("ChatsWaiting") { SampleChatsScreen(list.copy(subtitle = ChatsSubtitle.WaitingForNetwork)) }

    @Test
    fun syncing() = rule.captureScreen("ChatsSyncing") {
        SampleChatsScreen(list.copy(subtitle = ChatsSubtitle.Syncing(34)))
    }

    @Test
    fun cantConnect() = rule.captureScreen("ChatsCantConnect", setOf(Variant.Dark)) {
        SampleChatsScreen(list.copy(subtitle = ChatsSubtitle.CantConnect))
    }

    @Test
    fun loading() = rule.captureScreen("ChatsLoading") {
        SampleChatsScreen(ChatsUiState(subtitle = ChatsSubtitle.Connecting))
    }

    @Test
    fun noChats() = rule.captureScreen("ChatsEmptyList") { SampleChatsScreen(ChatsUiState(rows = emptyList())) }

    /** Change 018: a chat's draft in its row, "Draft:" in the error colour. */
    @Test
    fun draftRow() = rule.captureScreen("ChatsDraftRow") {
        val base = sampleRows.first { it.preview is Preview.Text && it.unread == null }
        SampleChatsScreen(
            ChatsUiState(
                rows = listOf(
                    base.copy(id = ChatId("a"), preview = Preview.Draft("Bringing the map and snacks")),
                    base.copy(id = ChatId("b"))
                )
            )
        )
    }

    @Test
    fun badgesAndReceipts() {
        rule.captureScreen("ChatsRowKinds", setOf(Variant.Dark)) { RowKinds() }
    }
}

/** Every badge, receipt and preview kind the mock does not show. */
@Composable
private fun RowKinds() {
    val base = sampleRows.first { it.preview is Preview.Text && it.unread == null }
    val rows =
        listOf(
            base.copy(id = ChatId("a"), unread = Badge.Count(120)),
            base.copy(id = ChatId("b"), unread = Badge.Dot),
            base.copy(id = ChatId("c"), unread = Badge.Count(3), muted = true, disappearing = true),
            base.copy(id = ChatId("d"), unread = Badge.Dot, muted = true),
            base.copy(
                id = ChatId("e"),
                preview = Preview.Text(Receipt.Pending, null, null, "On its way")
            ),
            base.copy(
                id = ChatId("f"),
                preview = Preview.Text(Receipt.Delivered, null, null, "Delivered")
            ),
            base.copy(
                id = ChatId("g"),
                preview = Preview.Text(Receipt.Failed, null, null, "Not sent")
            ),
            base.copy(
                id = ChatId("h"),
                preview = Preview.Text(null, ContentKind.MissedVoiceCall, null, "Missed voice call")
            ),
            base.copy(id = ChatId("i"), preview = Preview.Recording),
            base.copy(id = ChatId("j"), preview = Preview.Empty, time = null)
        )
    SampleChatsScreen(ChatsUiState(rows = rows))
}
