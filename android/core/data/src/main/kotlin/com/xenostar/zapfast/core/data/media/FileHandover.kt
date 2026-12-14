package com.xenostar.zapfast.core.data.media

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/** What handing a file to another app did (spec 019, "Documents"). */
enum class Handover {
    /** Opened in the app Android picked for its type. */
    Opened,

    /** The name and the declared type disagree, or the type is unknown: the owner picks the app. */
    Chooser,
    NoApp,

    /** An app package: never installed from here. */
    Refused,

    /** Not in the media folder: never handed over. */
    Outside
}

/** Hands a downloaded file to another app (spec 019); an interface so screens' tests can fake it. */
fun interface FileOpener {
    fun open(path: String, declaredMime: String, fileName: String?): Handover
}

/** Hands a downloaded file to another app through the file provider, read-only (spec 019). */
@Singleton
class FileHandover
@Inject
constructor(@param:ApplicationContext private val context: Context) : FileOpener {
    /** The provider's URI for a file; replaced in tests, which have no provider. */
    internal var uriFor: (File) -> Uri = { FileProvider.getUriForFile(context, "${context.packageName}.media", it) }

    /** Starts an activity; replaced in tests. */
    internal var startActivity: (Intent) -> Unit = { context.startActivity(it) }

    override fun open(path: String, declaredMime: String, fileName: String?): Handover {
        val file = File(path).canonicalFile
        val folder = File(context.cacheDir, MediaFolder.RELATIVE).canonicalFile
        val ext = extension(fileName?.takeIf { it.contains('.') } ?: file.name)
        val refused = when {
            !file.path.startsWith(folder.path + File.separator) -> Handover.Outside
            ext in PACKAGES || declaredMime.equals(APK_MIME, ignoreCase = true) -> Handover.Refused
            else -> null
        }
        if (refused != null) return refused
        val known = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
        val matches = known != null && known.equals(declaredMime, ignoreCase = true)
        val view = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uriFor(file), if (matches) known else "*/*")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        val intent = if (matches) {
            view
        } else {
            Intent.createChooser(view, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            startActivity(intent)
            if (matches) Handover.Opened else Handover.Chooser
        } catch (_: ActivityNotFoundException) {
            Handover.NoApp
        }
    }

    private companion object {
        val PACKAGES = setOf("apk", "apks", "xapk")
        const val APK_MIME = "application/vnd.android.package-archive"

        fun extension(name: String): String = name.substringAfterLast('.', "").lowercase()
    }
}
