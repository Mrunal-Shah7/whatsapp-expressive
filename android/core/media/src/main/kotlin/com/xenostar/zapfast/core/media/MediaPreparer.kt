package com.xenostar.zapfast.core.media

import com.xenostar.zapfast.core.model.PhotoEdit
import com.xenostar.zapfast.core.model.PixelSize
import com.xenostar.zapfast.core.model.SendItem
import com.xenostar.zapfast.core.model.UploadKind
import java.io.File

/** Why a file could not be made ready to send. */
enum class PrepareFailure { Unreadable, StorageFull, TooLarge }

sealed interface PrepareResult {
    /** What goes out: [document] with the picked bytes, otherwise as a photo or a video. */
    data class Ready(
        val file: File,
        val mime: String,
        val document: Boolean,
        val width: Int?,
        val height: Int?,
        val seconds: Int?,
        val sizeBytes: Long
    ) : PrepareResult {
        override fun toString(): String = "Ready(mime=$mime, document=$document, sizeBytes=$sizeBytes)"
    }

    data class Failed(val reason: PrepareFailure) : PrepareResult
}

/** Makes a picked file ready to send (spec 028, "Quality"): upright, without its details, and shrunk unless [hd]. */
interface MediaPreparer {
    /** Reads [input], the app's own copy, and leaves the result in [outputDir]. Cancelling it leaves nothing there. */
    suspend fun prepare(input: File, item: SendItem, hd: Boolean, outputDir: File): PrepareResult
}

/** Makes the small picture an upload's bubble shows. */
interface PreviewMaker {
    /**
     * Reads [source], a content URI or a path, as the owner edited it, and writes a JPEG of at most [side] pixels
     * each way to [output]. Returns its size, whose proportions are the file's; null when there is nothing to show.
     */
    suspend fun make(source: String, kind: UploadKind, edit: PhotoEdit?, output: File, side: Int = SMALL): PixelSize?

    companion object {
        /** Enough for a bubble. */
        const val SMALL = 480
    }
}
