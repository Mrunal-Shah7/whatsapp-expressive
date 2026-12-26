package com.xenostar.zapfast

import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.MessageRef
import com.xenostar.zapfast.core.model.OpenChat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

/** AC-9 (spec 029): what a notification's intent asks for, and that it asks once. */
@RunWith(AndroidJUnit4::class)
class OpenIntentTest {
    private val intent =
        Intent(Intent.ACTION_MAIN).putExtra(OpenChat.EXTRA_CHAT, "a").putExtra(OpenChat.EXTRA_MESSAGE, "m")

    @Test
    fun itNamesAMessage() = assertEquals(MessageRef(ChatId("a"), "m"), openRequestOf(intent, restored = false))

    @Test
    fun anOldOneAsksNothing() {
        assertNull("the screen is made again", openRequestOf(intent, restored = true))
        intent.addFlags(Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY)
        assertNull("from the recent apps", openRequestOf(intent, restored = false))
    }

    @Test
    fun anyOtherIsNoRequest() {
        assertNull(openRequestOf(null, restored = false))
        assertNull(openRequestOf(Intent(Intent.ACTION_MAIN), restored = false))
        assertNull(openRequestOf(Intent().putExtra(OpenChat.EXTRA_CHAT, "a"), restored = false))
    }
}
