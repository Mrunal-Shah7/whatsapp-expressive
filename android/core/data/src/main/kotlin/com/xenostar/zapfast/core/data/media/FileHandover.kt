package com.xenostar.zapfast.core.data.media

import android.content.ActivityNotFoundException
import android.content.ClipData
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

/** Offers a downloaded file to the phone's share sheet (spec 028); an interface so screens' tests can fake it. */
fun interface FileSharer {
    /** [Handover.Chooser] when the sheet opened. */
    fun share(path: String, declaredMime: String, fileName: String?): Handover
}

private val Packages = setOf("apk", "apks", "xapk")
private const val APK_MIME = "application/vnd.android.package-archive"

/** An app package is never opened, saved or shared from here (spec 019). */
fun isAppPackage(fileName: String?, mime: String): Boolean =
    extension(fileName.orEmpty()) in Packages || mime.equals(APK_MIME, ignoreCase = true)

private fun extension(name: String): String = name.substringAfterLast('.', "").lowercase()

/** Hands a downloaded file to another app through the file provider, read-only (spec 019). */
@Singleton
class FileHandover
@Inject
constructor(@param:ApplicationContext private val context: Context) :
    FileOpener,
    FileSharer {
    /** The provider's URI for a file; replaced in tests, which have no provider. */
    internal var uriFor: (File) -> Uri = { FileProvider.getUriForFile(context, "${context.packageName}.media", it) }

    /** Starts an activity; replaced in tests. */
    internal var startActivity: (Intent) -> Unit = { context.startActivity(it) }

    override fun open(path: String, declaredMime: String, fileName: String?): Handover {
        val file = File(path).canonicalFile
        val name = nameOf(file, fileName)
        refusal(file, name, declaredMime)?.let { return it }
        val known = MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension(name))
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

    override fun share(path: String, declaredMime: String, fileName: String?): Handover {
        val file = File(path).canonicalFile
        val name = nameOf(file, fileName)
        refusal(file, name, declaredMime)?.let { return it }
        val uri = uriFor(file)
        val send = Intent(Intent.ACTION_SEND)
            .setType(MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension(name)) ?: "*/*")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        // The sheet passes the right to read on from here.
        send.clipData = ClipData.newRawUri(null, uri)
        val sheet = Intent.createChooser(send, null)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        return try {
            startActivity(sheet)
            Handover.Chooser
        } catch (_: ActivityNotFoundException) {
            Handover.NoApp
        }
    }

    /** As Save would call it: marks and dots at its end do not hide what it is. */
    private fun nameOf(file: File, fileName: String?): String =
        SafeNames.clean(fileName)?.takeIf { it.contains('.') } ?: file.name

    private fun refusal(file: File, name: String, declaredMime: String): Handover? {
        val folder = File(context.cacheDir, MediaFolder.RELATIVE).canonicalFile
        return when {
            !file.path.startsWith(folder.path + File.separator) -> Handover.Outside
            isAppPackage(name, declaredMime) -> Handover.Refused
            else -> null
        }
    }
}
