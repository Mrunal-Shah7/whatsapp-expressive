package com.xenostar.zapfast.core.model

import org.junit.Assert.assertFalse
import org.junit.Test

/** AC-21 (spec 028): nothing written of an upload names its file, its chat, its message or what it says. */
class UploadLoggingTest {
    @Test
    fun theTextFormsHideWhatIsPrivate() {
        val chat = ChatId("15550001111@s.whatsapp.net")
        val item = SendItem(
            source = "content://media/secret",
            mime = "image/jpeg",
            sizeBytes = 5L,
            fileName = "secret.jpg",
            origin = SendOrigin.Gallery,
            caption = "secret",
            mentions = listOf("15550002222@s.whatsapp.net")
        )
        val id = UploadId("u1")
        val media = UploadMedia("image/jpeg", 5L, "secret.jpg", 1, 1, null, "/files/secret/preview.jpg")
        val state = UploadState.Sending("3EB0SECRET")
        val shown = listOf(
            item,
            SendBatch(chat, listOf(item), quoteId = "3EB0SECRET"),
            media,
            state,
            PendingUpload(id, chat, UploadKind.Photo, media, "secret", true, false, false, state, 0L),
            SendDraft(
                listOf(DraftItem("d1", item, thumbnail = "/files/secret/thumb.jpg")),
                current = "d1",
                origin = SendOrigin.Gallery,
                reply = DraftReply("3EB0SECRET", "Secret name", "secret", null),
                typed = "secret"
            ),
            DraftItem("d1", item, thumbnail = "/files/secret/thumb.jpg"),
            DraftReply("3EB0SECRET", "Secret name", "secret", null),
            UploadNotice(chat, UploadFailure.TooLarge),
            UploadEvent.Stored(id, chat, "3EB0SECRET"),
            UploadEvent.Sent(id, "3EB0SECRET")
        )
        for (text in shown.map { it.toString() }) {
            assertFalse(text, text.contains("secret", ignoreCase = true) || text.contains("1555"))
        }
    }
}
