package com.xenostar.zapfast.core.designsystem.component

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.designsystem.theme.SchemeSource
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** AC-1 and AC-2 (spec 028): the attach sheet's buttons, its camera page and the HD switch. */
@RunWith(AndroidJUnit4::class)
class AttachSheetTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun eachButtonDoesItsOwn() {
        val done = mutableListOf<String>()
        var page by mutableStateOf(AttachPage.Share)
        val actions = AttachActions(
            hd = false,
            onHd = { done += "hd $it" },
            onGallery = { done += "gallery" },
            onDocument = { done += "document" },
            onPhoto = { done += "photo" },
            onVideo = { done += "video" }
        )
        rule.setContent {
            ZapTheme(source = SchemeSource.Preview) { Column { AttachSheetContent(page, actions) { page = it } } }
        }
        rule.onNodeWithText("Gallery").performClick()
        rule.onNodeWithText("Document").performClick()
        rule.onNodeWithText("Send photos and videos in HD").assertIsOff().performClick()
        rule.onNodeWithText("Camera").performClick()
        rule.waitForIdle()
        assertEquals(AttachPage.Camera, page)
        rule.onNodeWithText("Take photo").performClick()
        rule.onNodeWithText("Record video").performClick()
        assertEquals(listOf("gallery", "document", "hd true", "photo", "video"), done)
    }
}
