package com.xenostar.zapfast.feature.conversation

import android.content.Context
import android.os.Looper
import android.provider.Settings
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.data.Conversation
import com.xenostar.zapfast.core.data.PhoneHistory
import com.xenostar.zapfast.core.testing.SampleConversations
import com.xenostar.zapfast.core.testing.Variant
import com.xenostar.zapfast.core.testing.captureScreen
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

/**
 * AC-2 (spec 016): Conv and ConvGroup at 390 × 844 dp with the mock's messages (DESIGN §12), beside
 * `docs/design/screens/Conv-*.png` and `ConvGroup-*.png`. Decorative motion is off, so each image is at rest.
 */
@RunWith(AndroidJUnit4::class)
class ConversationScreenshotTest {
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

    @Test
    fun conv() = rule.captureScreen("Conv", setOf(Variant.Dark, Variant.Light, Variant.Amoled, Variant.DarkLargeFont)) {
        SampleConversationScreen(mayaState)
    }

    @Test
    fun convGroup() = rule.captureScreen(
        "ConvGroup",
        setOf(Variant.Dark, Variant.Light, Variant.Amoled, Variant.DarkLargeFont, Variant.DarkRtl)
    ) {
        SampleConversationScreen(groupState)
    }

    @Test
    fun history() = rule.captureScreen("ConvHistory", setOf(Variant.Dark)) {
        val conversation =
            SampleConversations.mayaConversation.copy(archiveComplete = true, phone = PhoneHistory.NoAnswer)
        SampleConversationScreen(mayaState.copy(items = sampleItems(conversation, group = false)))
    }

    @Test
    fun empty() = rule.captureScreen("ConvEmpty", setOf(Variant.Dark)) {
        val conversation = Conversation(loaded = true, archiveComplete = true, phone = PhoneHistory.Loading)
        SampleConversationScreen(
            mayaState.copy(items = sampleItems(conversation, group = false), status = StatusLine.None, online = false)
        )
    }
}
