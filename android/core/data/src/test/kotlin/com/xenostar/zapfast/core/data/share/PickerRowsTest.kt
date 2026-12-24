package com.xenostar.zapfast.core.data.share

import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.ChatKind
import com.xenostar.zapfast.core.model.ChatSummary
import com.xenostar.zapfast.core.model.PickerRow
import com.xenostar.zapfast.core.testing.FakeChatRepository
import com.xenostar.zapfast.core.testing.FakeComposerRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Test

/** AC-18 (spec 022) and plan 030's AC-3: the writable chats, in the chat list's order. */
class PickerRowsTest {
    private fun chat(id: String, kind: ChatKind = ChatKind.Direct) =
        ChatSummary(ChatId(id), "Name $id", kind, 0L, 0, false, null, null, false, null)

    @Test
    fun writableChatsInTheListsOrder() = runBlocking {
        val chats = FakeChatRepository()
        val composer = FakeComposerRepository()
        val scope = CoroutineScope(Dispatchers.Default)
        composer.blocked.value = setOf("blocked")
        chats.chats.value = listOf(
            chat("z"),
            chat("admins", ChatKind.Group).copy(readOnly = true),
            chat("g", ChatKind.Group).copy(members = listOf("a", "b", "c")),
            chat("left", ChatKind.Group).copy(left = true),
            chat("blocked"),
            chat("list", ChatKind.Broadcast),
            chat("a")
        )
        val rows = withTimeout(5_000) { DefaultPickerRows(chats, composer, scope).rows.first { it != null } }
        scope.cancel()
        assertEquals(
            listOf(
                PickerRow(ChatId("z"), "Name z"),
                PickerRow(ChatId("g"), "Name g", members = 3),
                PickerRow(ChatId("a"), "Name a")
            ),
            rows
        )
    }
}
