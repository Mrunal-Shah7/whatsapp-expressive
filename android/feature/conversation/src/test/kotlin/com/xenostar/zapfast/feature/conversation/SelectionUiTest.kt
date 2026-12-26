package com.xenostar.zapfast.feature.conversation

import com.xenostar.zapfast.core.data.Names
import com.xenostar.zapfast.core.designsystem.shape.BubblePosition
import com.xenostar.zapfast.core.model.Attachment
import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.ChatMessage
import com.xenostar.zapfast.core.model.Contact
import com.xenostar.zapfast.core.model.ContentKind
import com.xenostar.zapfast.core.model.MediaKind
import com.xenostar.zapfast.core.model.MessageContent
import com.xenostar.zapfast.core.model.Reaction
import com.xenostar.zapfast.core.model.Receipt
import com.xenostar.zapfast.feature.conversation.SelectionAction.Copy
import com.xenostar.zapfast.feature.conversation.SelectionAction.Delete
import com.xenostar.zapfast.feature.conversation.SelectionAction.Edit
import com.xenostar.zapfast.feature.conversation.SelectionAction.Forward
import com.xenostar.zapfast.feature.conversation.SelectionAction.Info
import com.xenostar.zapfast.feature.conversation.SelectionAction.Pin
import com.xenostar.zapfast.feature.conversation.SelectionAction.Reply
import com.xenostar.zapfast.feature.conversation.SelectionAction.SelectText
import com.xenostar.zapfast.feature.conversation.SelectionAction.Star
import com.xenostar.zapfast.feature.conversation.SelectionAction.Unpin
import com.xenostar.zapfast.feature.conversation.SelectionAction.Unstar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** AC-3 and AC-5 (spec 022): the button table, the quick bar and where it goes, and who reacted. */
class SelectionUiTest {
    private val text = MessageContent.Text("hello")
    private val voice = MessageContent.Media(
        MediaKind.Voice,
        Attachment("audio/ogg", 1L, null, null, 12, null, null, null, null),
        null
    )
    private val photo = MessageContent.Labelled(ContentKind.Photo, "Photo", "The view", false)

    // One parameter for each column of the table.
    @Suppress("LongParameterList")
    private fun bubble(
        id: String = "1",
        content: MessageContent = text,
        own: Boolean = false,
        receipt: Receipt = if (own) Receipt.Read else Receipt.None,
        failed: Boolean = false,
        starred: Boolean = false,
        reactions: List<Reaction> = emptyList()
    ) = ConvItem.Bubble(
        ChatMessage(id, ChatId("a"), "s", null, own, 0L, content, receipt, reactions = reactions),
        emptyList(),
        BubblePosition.Single,
        null,
        NameColor.Primary,
        null,
        null,
        emptyList(),
        shownFailed = failed,
        starred = starred
    )

    private fun ui(vararg bubbles: ConvItem.Bubble, writable: Boolean = true, canEdit: Boolean = false) =
        selectionUi(bubbles.toList(), ChatRules(writable), connected = true) { canEdit }!!

    private fun actions(vararg bubbles: ConvItem.Bubble, writable: Boolean = true, canEdit: Boolean = false) =
        ui(*bubbles, writable = writable, canEdit = canEdit).actions

    /** AC-17 (spec 028): one downloaded file that is no app. */
    @Test
    fun aDownloadedFileIsSavedAndShared() {
        fun file(path: String?, name: String? = "map.pdf", mime: String = "application/pdf") = bubble(
            content = MessageContent.Media(
                MediaKind.Document,
                Attachment(mime, 5L, null, null, null, name, null, path, null),
                null
            )
        )

        fun kept(vararg bubbles: ConvItem.Bubble) =
            actions(*bubbles) intersect setOf(SelectionAction.Save, SelectionAction.Share)
        assertEquals(setOf(SelectionAction.Save, SelectionAction.Share), kept(file("/map.pdf")))
        assertTrue("not downloaded", kept(file(null)).isEmpty())
        assertTrue("an app", kept(file("/a", name = "game.apk")).isEmpty())
        assertTrue("two", kept(file("/a"), file("/b")).isEmpty())
        assertTrue("text", kept(bubble()).isEmpty())
        val once = bubble(content = labelled(ContentKind.ViewOnce, phoneOnly = true))
        assertTrue("view once", kept(once).isEmpty())
    }

    @Test
    fun oneMessage() {
        assertEquals(setOf(Reply, Forward, Copy, Star, Pin, Delete, SelectText), actions(bubble()))
        assertEquals(
            setOf(Reply, Forward, Copy, Star, Pin, Info, Edit, Delete, SelectText),
            actions(bubble(own = true), canEdit = true)
        )
        assertEquals(
            "a caption is text",
            setOf(Reply, Forward, Copy, Star, Pin, Delete, SelectText),
            actions(bubble(content = photo))
        )
        assertEquals("nothing to copy", setOf(Reply, Forward, Star, Pin, Delete), actions(bubble(content = voice)))
    }

    @Test
    fun aMessageWhatsAppDoesNotHave() {
        val waiting = bubble(own = true, receipt = Receipt.Pending)
        assertEquals("waiting", setOf(Copy, SelectText), actions(waiting))
        assertEquals("not sent", setOf(Copy, Delete, SelectText), actions(waiting.copy(shownFailed = true)))
        val failed = bubble(own = true, receipt = Receipt.Failed, failed = true)
        assertEquals("failed", setOf(Copy, Delete, SelectText), actions(failed))
        assertNull(ui(failed).quickBar)
    }

    @Test
    fun whereTheOwnerCannotWrite() {
        assertEquals(setOf(Forward, Copy, Star, Delete, SelectText), actions(bubble(), writable = false))
        assertNull(ui(bubble(), writable = false).quickBar)
    }

    @Test
    fun several() {
        val other = bubble("2", voice)
        assertEquals(setOf(Forward, Copy, Star, Delete), actions(bubble(), other, canEdit = true))
        assertNull(ui(bubble(), other).quickBar)
        val waiting = bubble("3", own = true, receipt = Receipt.Pending)
        assertEquals("only what fits all", setOf(Copy), actions(bubble(), waiting))
        assertEquals(setOf(Copy, Delete), actions(bubble(), waiting.copy(shownFailed = true)))
    }

    private fun labelled(kind: ContentKind?, phoneOnly: Boolean = false) =
        MessageContent.Labelled(kind, "label", null, phoneOnly)

    @Test
    fun whatCannotBeForwarded() {
        assertFalse(Forward in actions(bubble(content = labelled(ContentKind.Poll))))
        assertFalse(Forward in actions(bubble(content = MessageContent.Interactive("Choose"))))
        assertFalse("one of them", Forward in actions(bubble(), bubble("2", labelled(ContentKind.Poll))))
        val once = actions(bubble(content = labelled(ContentKind.ViewOnce, phoneOnly = true)))
        assertFalse(Forward in once)
        assertFalse("nor is it pinned", Pin in once)
    }

    @Test
    fun whoMayPin() {
        fun of(rules: ChatRules) = selectionUi(listOf(bubble()), rules, connected = true) { false }!!.actions
        assertFalse(Pin in of(ChatRules(writable = true, mayPin = false)))
        assertFalse(Pin in of(ChatRules(writable = false)))
        val pinned = of(ChatRules(writable = true, pinned = setOf("1")))
        assertTrue(Unpin in pinned)
        assertFalse(Pin in pinned)
        val locked = of(ChatRules(writable = true, mayPin = false, pinned = setOf("1")))
        assertFalse(Unpin in locked)
    }

    @Test
    fun onlyWhatFailedIsDeletedOffline() {
        fun deletes(vararg all: ConvItem.Bubble) =
            selectionUi(all.toList(), ChatRules(true), connected = false) { false }!!.deletes
        val failed = bubble(own = true, receipt = Receipt.Failed, failed = true)
        assertTrue(deletes(failed))
        assertFalse(deletes(failed, bubble("2")))
        assertFalse("without an answer", deletes(bubble(own = true, receipt = Receipt.Pending, failed = true)))
    }

    @Test
    fun starred() {
        val one = bubble(starred = true)
        assertTrue(Unstar in actions(one))
        assertFalse(Star in actions(one))
        assertTrue("one is not starred yet", Star in actions(one, bubble("2")))
        assertTrue(Unstar in actions(one, bubble("2", starred = true)))
    }

    @Test
    fun nothingSelected() = assertNull(selectionUi(emptyList(), ChatRules(true), true) { false })

    @Test
    fun theOwnersReactionIsMarkedAndAddedWhenItIsAnother() {
        val reactions = listOf(Reaction("a", false, "👍"), Reaction("me", true, "❤"))
        assertEquals("❤", ui(bubble(reactions = reactions)).quickBar!!.current)
        assertEquals("the heart without its mark is the same", QuickReactions, quickReactions("❤"))
        assertEquals(QuickReactions + "🦄", quickReactions("🦄"))
        assertEquals(QuickReactions, quickReactions(null))
    }

    @Test
    fun oneReactionInTwoForms() {
        val reactions = listOf(Reaction("a", false, "❤️"), Reaction("b", false, "❤"), Reaction("c", false, "👍"))
        assertEquals(listOf("❤️", "👍") to "3", reactionSummary(reactions))
    }

    @Test
    fun theOwnerFirstThenByName() {
        val names = Names(
            mapOf("a" to Contact("a", "zoe", null, null), "b" to Contact("b", "Ada", null, null)),
            setOf("me"),
            "You",
            "Unknown"
        ) { it }
        val rows = reactors(
            listOf(Reaction("a", false, "👍"), Reaction("b", false, "❤"), Reaction("me", true, "👍")),
            names
        )
        assertEquals(listOf("You", "Ada", "zoe"), rows.map { it.name })
        assertEquals(listOf(true, false, false), rows.map { it.own })
    }

    /** Over the bubble; under it without room; at the top when it is taller than the screen. */
    @Test
    fun wheresTheQuickBar() {
        fun top(from: Int, to: Int) = quickBarTop(from, to, height = 56, gap = 8, free = 600)
        assertEquals(236, top(300, 360))
        assertEquals(8, top(72, 130))
        assertEquals(138, top(71, 130))
        assertEquals(8, top(-20, 700))
    }

    @Test
    fun atMostAHundred() {
        val selected = SelectionController()
        val ids = (1..101).mapTo(LinkedHashSet()) { "$it" }
        ids.take(100).forEach { assertTrue(selected.toggle(it, ids)) }
        assertFalse(selected.toggle("101", ids))
        assertEquals(100, selected.state.value.ids.size)
        assertTrue("one of them can go", selected.toggle("1", ids))
        assertTrue(selected.toggle("101", ids))
    }

    /** What left the chat does not count, and does not come back selected. */
    @Test
    fun whatIsGoneIsForgotten() {
        val selected = SelectionController()
        selected.toggle("1", setOf("1", "2"))
        selected.toggle("2", setOf("2"))
        assertEquals(setOf("2"), selected.state.value.ids)
    }

    @Test
    fun textFormsShowNoIds() {
        val shown = listOf(
            ui(bubble("secret")),
            Selected(setOf("secret"), Panel.Reactions("secret")),
            PanelUi.Reactions(listOf(Reactor("secret", "secret", "🦄", false))),
            Marks(setOf("secret"), setOf("secret"))
        ).joinToString()
        assertFalse(shown, "secret" in shown || "🦄" in shown)
    }
}
