package com.xenostar.zapfast.core.data.media

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.webkit.MimeTypeMap
import androidx.test.core.app.ApplicationProvider
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

/** AC-10: which files are handed over, and how. */
@RunWith(RobolectricTestRunner::class)
class FileHandoverTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val started = mutableListOf<Intent>()
    private val handover = FileHandover(context).also {
        it.uriFor = { file -> Uri.parse("content://test/${file.name}") }
        it.startActivity = { intent -> started += intent }
    }
    private val folder = File(context.cacheDir, MediaFolder.RELATIVE)

    @Before
    fun types() {
        shadowOf(MimeTypeMap.getSingleton()).addExtensionMimeTypeMapping("pdf", "application/pdf")
        shadowOf(
            MimeTypeMap.getSingleton()
        ).addExtensionMimeTypeMapping("apk", "application/vnd.android.package-archive")
    }

    private fun file(name: String) = File(folder, name).path

    @Test
    fun matchingTypeOpens() {
        assertEquals(Handover.Opened, handover.open(file("3EB0.pdf"), "application/pdf", "Trail map.pdf"))
        assertEquals("application/pdf", started.single().type)
        assertEquals(
            Intent.FLAG_GRANT_READ_URI_PERMISSION,
            started.single().flags and Intent.FLAG_GRANT_READ_URI_PERMISSION
        )
    }

    @Test
    fun mismatchOrUnknownOpensTheChooser() {
        assertEquals(Handover.Chooser, handover.open(file("3EB0.pdf"), "image/jpeg", "Trail map.pdf"))
        assertEquals(Handover.Chooser, handover.open(file("3EB0.xyz"), "application/octet-stream", null))
        assertEquals(listOf(Intent.ACTION_CHOOSER, Intent.ACTION_CHOOSER), started.map { it.action })
    }

    @Test
    fun appPackagesAreRefused() {
        assertEquals(Handover.Refused, handover.open(file("3EB0.bin"), "application/octet-stream", "game.apk"))
        assertEquals(
            Handover.Refused,
            handover.open(file("3EB0.bin"), "application/vnd.android.package-archive", "notes.txt")
        )
        assertEquals(Handover.Refused, handover.open(file("3EB0.XAPK"), "application/zip", null))
        assertEquals(0, started.size)
    }

    @Test
    fun outsideTheMediaFolderIsNeverHandedOver() {
        assertEquals(Handover.Outside, handover.open(File(context.filesDir, "a.pdf").path, "application/pdf", null))
        assertEquals(Handover.Outside, handover.open(file("../../a.pdf"), "application/pdf", null))
        assertEquals(0, started.size)
    }

    @Test
    fun noApp() {
        handover.startActivity = { throw ActivityNotFoundException() }
        assertEquals(Handover.NoApp, handover.open(file("3EB0.pdf"), "application/pdf", null))
    }
}
