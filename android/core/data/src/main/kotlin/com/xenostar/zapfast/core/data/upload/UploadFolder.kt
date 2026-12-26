package com.xenostar.zapfast.core.data.upload

import android.content.Context
import com.xenostar.zapfast.core.model.UploadId
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject

/** Where items wait to be sent: a folder for each, with its copy, what goes out, and its preview (change 028). */
class UploadFolder internal constructor(private val root: File) {
    @Inject
    constructor(@ApplicationContext context: Context) : this(File(context.filesDir, "uploads"))

    fun of(id: UploadId): File = File(root, id.value).apply { mkdirs() }

    /** What the camera took and what was pasted, and the send preview's pictures. */
    fun picked(name: String): File = File(File(root, "picked").apply { mkdirs() }, name)

    /** Nothing waits any more. */
    fun wipe() {
        root.deleteRecursively()
    }
}
