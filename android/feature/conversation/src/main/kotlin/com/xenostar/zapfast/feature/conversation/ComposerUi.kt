package com.xenostar.zapfast.feature.conversation

import androidx.compose.ui.text.input.TextFieldValue
import com.xenostar.zapfast.core.designsystem.component.AttachPage
import com.xenostar.zapfast.core.model.LinkCard
import com.xenostar.zapfast.core.model.MediaKind
import com.xenostar.zapfast.core.model.Writable

/**
 * What the composer shows (change 018, plan "feature:conversation"): the field, its mode, the link preview, whether
 * the chat can be written to, and whether the send (or save) button takes a tap. The text form hides text, names and
 * links.
 */
data class ComposerUi(
    val value: TextFieldValue = TextFieldValue(""),
    val mode: Mode = Mode.Normal,
    val preview: PreviewUi? = null,
    val writable: Writable = Writable.Yes,
    val canSend: Boolean = false,
    /** The field should take the focus, with the keyboard, once it is on screen (change 022). */
    val wantsFocus: Boolean = false,
    /** What the attach sheet shows; null while it is closed (change 028). */
    val attach: AttachPage? = null
) {
    /** The field has sendable text: the button shows send (or the active save). */
    val hasText: Boolean get() = value.text.isNotBlank()

    override fun toString(): String =
        "ComposerUi(length=${value.text.length}, mode=$mode, preview=$preview, writable=$writable, canSend=$canSend)"

    sealed interface Mode {
        data object Normal : Mode

        /**
         * Replying to [id]; [name] null for the owner's own message ("yourself"). A [media] message without a caption
         * has a blank [summary]: the card says what it is, with the [seconds] of a sound.
         */
        data class Reply(
            val id: String,
            val name: String?,
            val summary: String,
            val media: MediaKind? = null,
            val seconds: Int? = null
        ) : Mode {
            override fun toString(): String = "Reply"
        }

        /** Editing [id], whose text was [original]. */
        data class Edit(val id: String, val original: String) : Mode {
            override fun toString(): String = "Edit"
        }
    }

    sealed interface PreviewUi {
        val url: String

        data class Loading(override val url: String) : PreviewUi {
            override fun toString(): String = "Loading"
        }

        data class Shown(val card: LinkCard) : PreviewUi {
            override val url: String get() = card.url

            override fun toString(): String = "Shown"
        }
    }
}
