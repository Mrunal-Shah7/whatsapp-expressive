package com.xenostar.zapfast.feature.conversation

import com.xenostar.zapfast.core.designsystem.generated.ZapIcon
import com.xenostar.zapfast.core.designsystem.generated.ZapIcons

private val TEXT = setOf("txt", "doc", "docx", "odt", "rtf", "xls", "xlsx", "ods", "csv", "ppt", "pptx", "odp")
private val ARCHIVES = setOf("zip", "rar", "7z", "tar", "gz")
private val IMAGES = setOf("jpg", "jpeg", "png", "webp", "heic", "gif", "bmp")
private val VIDEOS = setOf("mp4", "mkv", "mov", "webm", "3gp")

/** A file name's extension, lower case; empty when it has none. */
fun extensionOf(name: String?): String = name?.substringAfterLast('.', "")?.lowercase().orEmpty()

/** A document's icon by its extension (spec 019, "Documents"). */
fun docIcon(ext: String): ZapIcon = when (ext) {
    "pdf" -> ZapIcons.PictureAsPdf
    in TEXT -> ZapIcons.Description
    in ARCHIVES -> ZapIcons.FolderZip
    in IMAGES -> ZapIcons.Image
    in VIDEOS -> ZapIcons.Movie
    else -> ZapIcons.AttachFile
}

/**
 * A document's detail line: the extension in capitals, the pages, the size, joined by " · ", each left out when
 * unknown. [pagesText] and [sizeText] come from resources and Android's formatter.
 */
fun docDetail(ext: String, pagesText: String?, sizeText: String?): String =
    listOfNotNull(ext.uppercase().ifEmpty { null }, pagesText, sizeText).joinToString(" · ")
