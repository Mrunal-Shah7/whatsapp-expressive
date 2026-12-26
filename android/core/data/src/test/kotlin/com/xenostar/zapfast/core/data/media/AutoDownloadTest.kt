package com.xenostar.zapfast.core.data.media

import com.xenostar.zapfast.core.data.network.NetworkKind
import com.xenostar.zapfast.core.data.network.NetworkSnapshot
import com.xenostar.zapfast.core.data.network.kind
import com.xenostar.zapfast.core.model.MediaKind
import org.junit.Assert.assertEquals
import org.junit.Test

/** AC-3: kind × network × size. */
class AutoDownloadTest {
    @Test
    fun kindByNetwork() {
        val allowed = NetworkKind.entries.associateWith { network ->
            MediaKind.entries.filter { AutoDownload.allows(it, 1_000L, network) }.toSet()
        }
        assertEquals(MediaKind.entries.toSet(), allowed[NetworkKind.Unmetered])
        // Spec 029: voice notes too, other sounds not.
        assertEquals(setOf(MediaKind.Photo, MediaKind.Gif, MediaKind.Voice), allowed[NetworkKind.Metered])
        assertEquals(emptySet<MediaKind>(), allowed[NetworkKind.Roaming])
        assertEquals(emptySet<MediaKind>(), allowed[NetworkKind.Restricted])
        assertEquals(emptySet<MediaKind>(), allowed[NetworkKind.None])
    }

    @Test
    fun sizeLimit() {
        assertEquals(true, AutoDownload.allows(MediaKind.Video, AutoDownload.LIMIT, NetworkKind.Unmetered))
        assertEquals(false, AutoDownload.allows(MediaKind.Video, AutoDownload.LIMIT + 1, NetworkKind.Unmetered))
        assertEquals("an unknown size is 0", true, AutoDownload.allows(MediaKind.Photo, 0L, NetworkKind.Metered))
    }

    @Test
    fun networkKind() {
        val usable = NetworkSnapshot(usable = true, handle = 1L)
        assertEquals(NetworkKind.Unmetered, usable.kind)
        assertEquals(NetworkKind.Metered, usable.copy(metered = true).kind)
        assertEquals(NetworkKind.Restricted, usable.copy(metered = true, restricted = true).kind)
        assertEquals(NetworkKind.Roaming, usable.copy(metered = true, restricted = true, roaming = true).kind)
        assertEquals(NetworkKind.None, usable.copy(usable = false, roaming = true).kind)
    }
}
