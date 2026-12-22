package com.xenostar.zapfast.feature.conversation

import com.xenostar.zapfast.core.designsystem.generated.ZapIcons
import org.junit.Assert.assertEquals
import org.junit.Test

/** AC-2: icons by extension and the detail line. */
class DocumentWordsTest {
    @Test
    fun icons() {
        assertEquals(ZapIcons.PictureAsPdf, docIcon(extensionOf("Trail map.PDF")))
        assertEquals(ZapIcons.Description, docIcon("xlsx"))
        assertEquals(ZapIcons.FolderZip, docIcon("7z"))
        assertEquals(ZapIcons.Image, docIcon("heic"))
        assertEquals(ZapIcons.Movie, docIcon("mkv"))
        assertEquals(ZapIcons.AttachFile, docIcon(extensionOf("notes")))
    }

    @Test
    fun detail() {
        assertEquals("PDF · 3 pages · 2.4 MB", docDetail("pdf", "3 pages", "2.4 MB"))
        assertEquals("2.4 MB", docDetail("", null, "2.4 MB"))
        assertEquals("ZIP", docDetail("zip", null, null))
    }
}
