package com.xenostar.zapfast.feature.conversation

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import com.xenostar.zapfast.core.designsystem.theme.SchemeSource
import com.xenostar.zapfast.core.designsystem.theme.ThemeMode
import com.xenostar.zapfast.core.designsystem.theme.ThemePrefs
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme
import com.xenostar.zapfast.core.model.markup.parseMarkup
import com.xenostar.zapfast.core.samples.SampleConversations
import com.xenostar.zapfast.core.testing.RaisedViolet
import com.xenostar.zapfast.core.testing.setAnimatorScale
import com.xenostar.zapfast.core.testing.zapRoborazziOptions
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Spec 022: what opens over the conversation. Each is a window of its own, so it has its own image. */
@RunWith(AndroidJUnit4::class)
class PanelScreenshots {
    @get:Rule
    val rule = createComposeRule()

    @Before
    fun still() = setAnimatorScale(0f)

    @After
    fun restore() = setAnimatorScale(1f)

    private fun capture(
        name: String,
        mode: ThemeMode,
        source: SchemeSource = SchemeSource.Preview,
        content: @Composable () -> Unit
    ) {
        rule.setContent { ZapTheme(ThemePrefs(mode), source) { content() } }
        rule.waitForIdle()
        rule.onNode(isDialog() or isPopup()).captureRoboImage("src/test/snapshots/$name.png", zapRoborazziOptions)
    }

    private val reactions = PanelUi.Reactions(
        listOf(
            Reactor(SampleConversations.OWN_ID, "You", "👍", own = true),
            Reactor(SampleConversations.JONAS, "Jonas", "❤️", own = false),
            Reactor("nina", "Nina", "👍", own = false)
        )
    )

    @Test
    fun reactionsDark() = capture("PanelReactions-dark", ThemeMode.Dark) {
        ConversationPanel(reactions, SelectionCallbacks())
    }

    @Test
    fun reactionsLight() = capture("PanelReactions-light", ThemeMode.Light) {
        ConversationPanel(reactions, SelectionCallbacks())
    }

    @Test
    fun reactionsRaised() = capture("PanelReactionsRaised-dark", ThemeMode.Dark, RaisedViolet) {
        ConversationPanel(reactions, SelectionCallbacks())
    }

    @Test
    fun selectText() = capture("PanelSelectText-dark", ThemeMode.Dark) {
        val text = "*Eagle ridge* on Saturday? The map is at trails.example.org/eagle-ridge"
        ConversationPanel(PanelUi.SelectText(parseMarkup(text)), SelectionCallbacks())
    }

    @Test
    fun deleteOwn() = capture("PanelDelete-dark", ThemeMode.Dark) {
        ConversationPanel(PanelUi.Delete(1, everyone = true), SelectionCallbacks())
    }

    @Test
    fun deleteSeveralLight() = capture("PanelDelete-light", ThemeMode.Light) {
        ConversationPanel(PanelUi.Delete(3, everyone = false), SelectionCallbacks())
    }

    @Test
    fun pinTime() = capture("PanelPinTime-dark", ThemeMode.Dark) {
        ConversationPanel(PanelUi.PinTime, SelectionCallbacks())
    }

    @Test
    fun pinTimeLight() = capture("PanelPinTime-light", ThemeMode.Light) {
        ConversationPanel(PanelUi.PinTime, SelectionCallbacks())
    }

    @Test
    fun pins() = capture("PanelPins-dark", ThemeMode.Dark) {
        val rows = listOf(
            PinUi("a", "Meet at the north lot, 7:00 sharp", own = true, by = null, pinnedAtMs = 0L),
            PinUi("b", "Weather says clear until 3pm. Let’s vote on the route", false, "Jonas Weber", 0L),
            PinUi("c", "Photo", own = false, by = null, pinnedAtMs = 0L)
        )
        ConversationPanel(PanelUi.Pins(rows), SelectionCallbacks()) { "Yesterday, 21:41" }
    }
}
