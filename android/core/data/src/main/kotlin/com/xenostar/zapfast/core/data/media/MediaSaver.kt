package com.xenostar.zapfast.core.data.media

import com.xenostar.zapfast.core.model.MediaKind

sealed interface SaveResult {
    /** [folder] as the owner finds it: "Pictures/ZapFast". */
    data class Saved(val folder: String) : SaveResult

    data object StorageFull : SaveResult

    /** An app package: never saved from here. */
    data object Refused : SaveResult

    data object Failed : SaveResult
}

/** Copies a downloaded file to the phone's shared storage (spec 028, "Save and share"). */
fun interface MediaSaver {
    /** [fileName] is what the sender called it, if anything; [timeMs] names it otherwise. */
    suspend fun save(path: String, kind: MediaKind, fileName: String?, mime: String, timeMs: Long): SaveResult
}
