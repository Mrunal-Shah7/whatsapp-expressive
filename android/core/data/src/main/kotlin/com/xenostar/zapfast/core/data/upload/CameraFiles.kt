package com.xenostar.zapfast.core.data.upload

import android.content.Context
import androidx.core.content.FileProvider
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.util.UUID
import javax.inject.Inject

/** A new file for the phone's camera app to write: [path] for ZapFast, [uri] for the camera. */
data class CameraFile(val path: String, val uri: String) {
    override fun toString(): String = "CameraFile"
}

interface CameraFiles {
    fun next(video: Boolean): CameraFile

    /** Whether something was taken; a file left empty is deleted. */
    fun taken(path: String): Boolean

    fun delete(path: String)
}

class AndroidCameraFiles
@Inject
constructor(
    @param:ApplicationContext private val context: Context,
    private val folders: UploadFolder
) : CameraFiles {
    override fun next(video: Boolean): CameraFile {
        val file = folders.picked("${UUID.randomUUID()}.${if (video) "mp4" else "jpg"}")
        // Some camera apps write only to a file that is there.
        file.createNewFile()
        return CameraFile(
            file.path,
            FileProvider.getUriForFile(context, "${context.packageName}.media", file).toString()
        )
    }

    override fun taken(path: String): Boolean = (File(path).length() > 0).also { if (!it) delete(path) }

    override fun delete(path: String) {
        File(path).delete()
    }
}
