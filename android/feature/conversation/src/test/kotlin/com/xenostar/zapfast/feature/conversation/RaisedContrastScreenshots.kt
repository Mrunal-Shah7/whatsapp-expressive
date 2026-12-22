package com.xenostar.zapfast.feature.conversation

import android.content.Context
import android.os.Looper
import android.provider.Settings
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.text.input.TextFieldValue
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import com.xenostar.zapfast.core.designsystem.component.MenuItem
import com.xenostar.zapfast.core.designsystem.component.MessageMenu
import com.xenostar.zapfast.core.designsystem.generated.ZapIcons
import com.xenostar.zapfast.core.designsystem.theme.SchemeSource
import com.xenostar.zapfast.core.designsystem.theme.ThemeMode
import com.xenostar.zapfast.core.designsystem.theme.ThemePrefs
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme
import com.xenostar.zapfast.core.model.Receipt
import com.xenostar.zapfast.core.samples.SampleConversations
import com.xenostar.zapfast.core.testing.RaisedViolet
import com.xenostar.zapfast.core.testing.Variant
import com.xenostar.zapfast.core.testing.captureScreen
import com.xenostar.zapfast.core.testing.zapRoborazziOptions
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

/** AC-6 and AC-8 (spec 024): the conversation at high contrast in the app's own colours, from a fixed violet. */
@RunWith(AndroidJUnit4::class)
class RaisedContrastScreenshots {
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

    private val mention = SampleConversations.groupConversation.messages.first { it.mentions.isNotEmpty() }

    /** Own messages delivered, read, forwarded and not sent, with a quote, a mention, a link and its card. */
    private val messages =
        SampleConversations.mayaMessagesWithCard.let { sample ->
            val own = sample.first { it.fromMe }
            sample.take(2).map { it.copy(id = "own-" + it.id, fromMe = true, receipt = Receipt.Read) } +
                own.copy(
                    id = "delivered",
                    receipt = Receipt.Delivered,
                    forwarded = true,
                    reactions = emptyList(),
                    content = mention.content,
                    mentions = mention.mentions
                ) +
                own.copy(id = "failed", receipt = Receipt.Failed, quote = null, reactions = emptyList()) +
                sample.first()
        }

    private val state =
        mayaState.copy(
            items = sampleItems(SampleConversations.mayaConversation.copy(messages = messages), group = false)
        )

    @Test
    fun conversation() = rule.captureScreen("ConvRaised", source = RaisedViolet) {
        SampleConversationScreen(
            state,
            composer = ComposerUi(
                value = TextFieldValue("Sure!"),
                mode = ComposerUi.Mode.Reply("m6", "Maya", "Sounds great, see you at 7 at the trailhead"),
                canSend = true
            )
        )
    }

    /** The same messages at standard contrast: read ticks beside delivered ones in the app's own colours. */
    @Test
    fun standard() = rule.captureScreen("ConvTicks", source = SchemeSource.Fixed(0xFF7A6BC1.toInt(), 0.0)) {
        SampleConversationScreen(state)
    }

    /** The group: a mention, a reaction, the typing bubble. */
    @Test
    fun group() = rule.captureScreen("ConvGroupRaised", source = RaisedViolet) { SampleConversationScreen(groupState) }

    /** Scrolled up in a long chat, so the jump button shows, with the unread pill on the way. */
    @Test
    fun scrolledUp() {
        val long = List(LONG) { SampleConversations.mayaMessages[0].copy(id = "long-$it") }
        val items =
            sampleItems(
                SampleConversations.mayaConversation.copy(messages = long),
                group = false,
                dividerId = "long-$DIVIDER",
                unread = LONG - DIVIDER
            )
        rule.captureScreen(
            "ConvJumpRaised",
            source = RaisedViolet,
            before = {
                repeat(2) { onNodeWithTag(LIST_TAG).performTouchInput { swipeDown() } }
                waitForIdle()
                onNodeWithTag(JUMP_TAG).assertExists()
            }
        ) { SampleConversationScreen(mayaState.copy(items = items, jumpCount = 3)) }
    }

    /** The menu is a window of its own, so it has its own image. */
    @Test
    fun menu() {
        rule.setContent {
            ZapTheme(ThemePrefs(ThemeMode.Dark), RaisedViolet) {
                MessageMenu(true, {}, listOf(MenuItem("Reply", ZapIcons.Reply) {}, MenuItem("Edit", ZapIcons.Edit) {}))
            }
        }
        rule.onNode(isPopup()).captureRoboImage("src/test/snapshots/MenuRaised-dark.png", zapRoborazziOptions)
    }

    private companion object {
        const val LONG = 30
        const val DIVIDER = 3
    }
}
