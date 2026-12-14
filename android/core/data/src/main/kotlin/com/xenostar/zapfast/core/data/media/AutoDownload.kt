package com.xenostar.zapfast.core.data.media

import com.xenostar.zapfast.core.data.network.NetworkKind
import com.xenostar.zapfast.core.model.MediaKind

/** Which attachments download by themselves on which network (spec 019, "Automatic downloads"). */
object AutoDownload {
    /** The core's limit for downloads nobody asked for (`model.rs`, `ATTACHMENT_DOWNLOAD_LIMIT`). */
    const val LIMIT: Long = 64L * 1024 * 1024

    fun allows(kind: MediaKind, sizeBytes: Long, network: NetworkKind): Boolean = sizeBytes <= LIMIT &&
        when (network) {
            NetworkKind.Unmetered -> true
            NetworkKind.Metered -> kind == MediaKind.Photo || kind == MediaKind.Gif
            NetworkKind.Roaming, NetworkKind.Restricted, NetworkKind.None -> false
        }
}
