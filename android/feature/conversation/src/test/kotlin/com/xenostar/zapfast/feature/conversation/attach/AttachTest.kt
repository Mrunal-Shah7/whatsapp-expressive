package com.xenostar.zapfast.feature.conversation.attach

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.MediaStore
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.core.app.ActivityOptionsCompat
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.model.SendOrigin
import com.xenostar.zapfast.core.testing.FakeCameraFiles
import com.xenostar.zapfast.feature.conversation.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** AC-3 (spec 028): the phone's pickers and camera, on a registry that answers for them. */
@RunWith(AndroidJUnit4::class)
class AttachTest {
    @get:Rule
    val rule = createComposeRule()

    private val camera = FakeCameraFiles()
    private val picked = mutableListOf<Pair<List<String>, SendOrigin>>()
    private val problems = mutableListOf<Int>()
    private val launched = mutableListOf<ActivityResultContract<*, *>>()
    private val intents = mutableListOf<Intent>()

    /** What the other app answers; null is no app at all. */
    private var answer: (() -> Any?)? = null
    private lateinit var attach: Attach

    private val registry = object : ActivityResultRegistry() {
        override fun <I, O> onLaunch(
            requestCode: Int,
            contract: ActivityResultContract<I, O>,
            input: I,
            options: ActivityOptionsCompat?
        ) {
            launched += contract
            intents += contract.createIntent(ApplicationProvider.getApplicationContext<Context>(), input)
            val said = answer ?: throw ActivityNotFoundException()
            dispatchResult(requestCode, said())
        }
    }

    private fun show(room: Int = 30) = rule.setContent {
        val owner = object : ActivityResultRegistryOwner {
            override val activityResultRegistry = registry
        }
        CompositionLocalProvider(LocalActivityResultRegistryOwner provides owner) {
            attach = rememberAttach(room, camera, { problems += it }) { sources, origin -> picked += sources to origin }
        }
    }

    private fun tap(what: () -> Unit) {
        rule.runOnIdle(what)
        rule.waitForIdle()
    }

    @Test
    fun theGalleryGivesSeveral() {
        show()
        answer = { listOf(Uri.parse("content://a"), Uri.parse("content://b")) }
        tap { attach.gallery() }
        assertEquals(listOf(listOf("content://a", "content://b") to SendOrigin.Gallery), picked)
        answer = { emptyList<Uri>() }
        tap { attach.gallery() }
        assertEquals("backing out picks nothing", 1, picked.size)
    }

    @Test
    fun withRoomForOneTheGalleryGivesOne() {
        show(room = 1)
        answer = { Uri.parse("content://a") }
        tap { attach.gallery() }
        assertTrue(launched.single() is ActivityResultContracts.PickVisualMedia)
        assertEquals(listOf(listOf("content://a") to SendOrigin.Gallery), picked)
    }

    @Test
    fun documentsComeAsDocuments() {
        show()
        answer = { listOf(Uri.parse("content://d")) }
        tap { attach.document() }
        assertEquals(listOf(listOf("content://d") to SendOrigin.Document), picked)
    }

    @Test
    fun theCameraWritesToItsFile() {
        show()
        answer = { true }
        tap { attach.photo() }
        tap { attach.video() }
        assertEquals(listOf("photo1", "video2"), picked.map { it.first.single() })
        val intent = intents.first()
        assertEquals(MediaStore.ACTION_IMAGE_CAPTURE, intent.action)
        assertEquals("content://camera/photo1", intent.clipData!!.getItemAt(0).uri.toString())
        assertTrue(intent.flags and Intent.FLAG_GRANT_WRITE_URI_PERMISSION != 0)
    }

    @Test
    fun aCancelledCameraLeavesNoFile() {
        show()
        answer = { false }
        tap { attach.photo() }
        answer = { true }
        camera.empty += "video2"
        tap { attach.video() }
        assertEquals(listOf("photo1", "video2"), camera.deleted)
        assertTrue(picked.isEmpty())
    }

    @Test
    fun noAppForItIsSaid() {
        show()
        tap { attach.photo() }
        tap { attach.document() }
        assertEquals(listOf(R.string.attach_no_app, R.string.attach_no_app), problems)
        assertEquals(listOf("photo1"), camera.deleted)
    }
}
