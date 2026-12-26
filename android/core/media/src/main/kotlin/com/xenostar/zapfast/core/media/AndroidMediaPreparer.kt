package com.xenostar.zapfast.core.media

import android.content.Context
import com.xenostar.zapfast.core.model.SendItem
import com.xenostar.zapfast.core.model.SendRules
import com.xenostar.zapfast.core.model.UploadKind
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Prepares each kind its own way; a document is only copied, with the bytes that were picked. */
@Singleton
internal class AndroidMediaPreparer
@Inject
constructor(@ApplicationContext context: Context) : MediaPreparer {
    private val photos = PhotoPreparer()
    private val videos = VideoPreparer(context)

    override suspend fun prepare(input: File, item: SendItem, hd: Boolean, outputDir: File): PrepareResult =
        withContext(Dispatchers.IO) {
            when (SendRules.kindOf(item)) {
                UploadKind.Photo -> photos.prepare(input, item.edit, hd, File(outputDir, "ready.jpg"))

                UploadKind.Video -> videos.prepare(input, hd, File(outputDir, "ready.mp4"))

                UploadKind.Document -> document(input, item, outputDir)

                // The queue sends a recording as it is.
                UploadKind.Voice -> PrepareResult.Failed(PrepareFailure.Unreadable)
            }
        }

    private fun document(input: File, item: SendItem, outputDir: File): PrepareResult {
        val extension = item.fileName?.substringAfterLast('.', "").orEmpty().filter { it.isLetterOrDigit() }
        val output = File(outputDir, if (extension.isEmpty()) "ready" else "ready.$extension")
        return try {
            when {
                input.length() > SendRules.MAX_BYTES -> PrepareResult.Failed(PrepareFailure.TooLarge)

                !FreeSpace.Phone.holds(input.length(), outputDir) -> PrepareResult.Failed(PrepareFailure.StorageFull)

                else -> {
                    input.copyTo(output, overwrite = true)
                    PrepareResult.Ready(output, item.mime, document = true, null, null, null, output.length())
                }
            }
        } catch (error: IOException) {
            output.delete()
            error.asFailure()
        }
    }
}
