package com.xenostar.zapfast.feature.conversation.attach

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.ManagedActivityResultLauncher
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.core.net.toUri
import com.xenostar.zapfast.core.data.upload.CameraFiles
import com.xenostar.zapfast.core.model.SendOrigin
import com.xenostar.zapfast.feature.conversation.R
import java.io.IOException

/** Opens the phone's own pickers and camera (change 028): ZapFast asks no permission for any of them. */
class Attach(val gallery: () -> Unit, val document: () -> Unit, val photo: () -> Unit, val video: () -> Unit)

/**
 * The launchers for what can be attached; at most [room] from the gallery. [onPicked] is told what was chosen or taken,
 * never nothing; [onProblem] gets the string that says why a picker did not open.
 */
@Composable
fun rememberAttach(
    room: Int,
    camera: CameraFiles,
    onProblem: (Int) -> Unit,
    onPicked: (List<String>, SendOrigin) -> Unit
): Attach {
    val picked by rememberUpdatedState { sources: List<String>, origin: SendOrigin ->
        if (sources.isNotEmpty()) onPicked(sources, origin)
    }
    val problem by rememberUpdatedState(onProblem)
    val rooms by rememberUpdatedState(room)
    // Kept: the activity may be made anew while the camera app is open.
    var underWay by rememberSaveable { mutableStateOf<String?>(null) }
    val onTaken = { done: Boolean ->
        underWay?.let { path ->
            underWay = null
            if (!done) {
                camera.delete(path)
            } else if (camera.taken(path)) {
                picked(listOf(path), SendOrigin.Camera)
            }
        }
        Unit
    }

    val one = rememberLauncherForActivityResult(PickVisualMedia()) {
        picked(listOfNotNull(it?.toString()), SendOrigin.Gallery)
    }
    val several = rememberLauncherForActivityResult(
        // The picker takes no fewer than two.
        remember(room) { ActivityResultContracts.PickMultipleVisualMedia(room.coerceAtLeast(2)) }
    ) { picked(it.map(Uri::toString), SendOrigin.Gallery) }
    val documents = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) {
        picked(it.map(Uri::toString), SendOrigin.Document)
    }
    val photo = rememberLauncherForActivityResult(TakePhoto(), onTaken)
    val video = rememberLauncherForActivityResult(RecordVideo(), onTaken)

    return remember(camera) {
        fun open(launch: () -> Unit): Boolean = try {
            launch()
            true
        } catch (_: ActivityNotFoundException) {
            problem(R.string.attach_no_app)
            false
        }

        fun take(launcher: ManagedActivityResultLauncher<Uri, Boolean>, video: Boolean) {
            val file = try {
                camera.next(video)
            } catch (_: IOException) {
                return problem(R.string.media_storage_full)
            }
            underWay = file.path
            if (!open { launcher.launch(file.uri.toUri()) }) {
                underWay = null
                camera.delete(file.path)
            }
        }
        Attach(
            gallery = {
                val request = PickVisualMediaRequest(PickVisualMedia.ImageAndVideo)
                open { if (rooms > 1) several.launch(request) else one.launch(request) }
            },
            document = { open { documents.launch(arrayOf("*/*")) } },
            photo = { take(photo, video = false) },
            video = { take(video, video = true) }
        )
    }
}

private class TakePhoto : ActivityResultContracts.TakePicture() {
    override fun createIntent(context: Context, input: Uri): Intent = super.createIntent(context, input).lending(input)
}

private class RecordVideo : ActivityResultContracts.CaptureVideo() {
    override fun createIntent(context: Context, input: Uri): Intent = super.createIntent(context, input).lending(input)
}

/** Lets the camera app write to [uri]: not every phone grants that for the extra alone. */
private fun Intent.lending(uri: Uri): Intent = apply {
    clipData = ClipData.newRawUri("", uri)
    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
}
