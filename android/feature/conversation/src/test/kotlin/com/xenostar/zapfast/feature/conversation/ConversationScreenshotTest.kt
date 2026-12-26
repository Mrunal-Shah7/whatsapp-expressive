package com.xenostar.zapfast.feature.conversation

import android.content.Context
import android.os.Looper
import android.provider.Settings
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.data.Conversation
import com.xenostar.zapfast.core.data.PhoneHistory
import com.xenostar.zapfast.core.designsystem.component.AttachPage
import com.xenostar.zapfast.core.model.PendingUpload
import com.xenostar.zapfast.core.model.Pin
import com.xenostar.zapfast.core.model.UploadFailure
import com.xenostar.zapfast.core.model.UploadId
import com.xenostar.zapfast.core.model.UploadKind
import com.xenostar.zapfast.core.model.UploadMedia
import com.xenostar.zapfast.core.model.UploadState
import com.xenostar.zapfast.core.model.Writable
import com.xenostar.zapfast.core.samples.SampleConversations
import com.xenostar.zapfast.core.testing.Variant
import com.xenostar.zapfast.core.testing.captureScreen
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

/**
 * AC-2 (spec 016): Conv and ConvGroup at 390 × 844 dp with the mock's messages (DESIGN §12), beside
 * `docs/design/screens/Conv-*.png` and `ConvGroup-*.png`. Decorative motion is off, so each image is at rest.
 */
@RunWith(AndroidJUnit4::class)
class ConversationScreenshotTest {
    @get:Rule
    val rule = createComposeRule()

    private val resolver get() = ApplicationProvider.getApplicationContext<Context>().contentResolver

    private fun setAnimatorScale(scale: Float) {
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, scale)
        resolver.notifyChange(Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE), null)
        shadowOf(Looper.getMainLooper()).idle()
    }

    @Before
    fun still() = setAnimatorScale(0f)

    @After
    fun restore() = setAnimatorScale(1f)

    @Test
    fun conv() = rule.captureScreen("Conv", setOf(Variant.Dark, Variant.Light, Variant.Amoled, Variant.DarkLargeFont)) {
        // Change 018: m2 carries the mock's link card.
        val conversation = SampleConversations.mayaConversation.copy(
            messages = SampleConversations.mayaMessagesWithCard
        )
        SampleConversationScreen(mayaState.copy(items = sampleItems(conversation, group = false)))
    }

    /** Change 018: replying to Nina in the group, beside `ComposerReply-*.png` (without its mention list). */
    @Test
    fun composerReply() = rule.captureScreen(
        "ComposerReply",
        setOf(Variant.Dark, Variant.Light, Variant.DarkLargeFont)
    ) {
        SampleConversationScreen(
            groupState,
            composer = ComposerUi(
                value = TextFieldValue("Sure!", TextRange(5)),
                mode = ComposerUi.Mode.Reply("g3", "Nina", "@You can you bring the spare poles?"),
                canSend = true
            )
        )
    }

    /** Change 018: an Arabic reply, right to left. */
    @Test
    fun composerRtl() = rule.captureScreen("ComposerRtl", setOf(Variant.DarkRtl)) {
        SampleConversationScreen(
            mayaState,
            composer = ComposerUi(
                value = TextFieldValue("مرحبا، أراك في السابعة"),
                mode = ComposerUi.Mode.Reply("m6", "Maya", "Sounds great, see you at 7 at the trailhead"),
                canSend = true
            )
        )
    }

    /** Change 018: a link typed, its card in the composer; then editing a message. */
    @Test
    fun composerPreview() = rule.captureScreen("ComposerPreview", setOf(Variant.Dark, Variant.Light)) {
        SampleConversationScreen(
            mayaState,
            composer = ComposerUi(
                value = TextFieldValue("Look https://trails.example.org/eagle-ridge"),
                preview = ComposerUi.PreviewUi.Shown(SampleConversations.trailCard),
                canSend = true
            )
        )
    }

    @Test
    fun composerEdit() = rule.captureScreen("ComposerEdit", setOf(Variant.Dark)) {
        SampleConversationScreen(
            mayaState,
            composer = ComposerUi(
                value = TextFieldValue("Yes, dry all weekend. Perfect timing!"),
                mode = ComposerUi.Mode.Edit("m3", "Yes, dry all weekend. Perfect timing"),
                canSend = true
            )
        )
    }

    /** Change 018: pending, waiting for the connection, and not sent. */
    @Test
    fun sendStates() = rule.captureScreen("ConvSendStates", setOf(Variant.Dark, Variant.Light)) {
        val conversation = SampleConversations.mayaConversation.copy(
            messages = SampleConversations.mayaMessages + SampleConversations.ownSends
        )
        val sends = SendState(waiting = SampleConversations.mayaWaiting)
        SampleConversationScreen(mayaState.copy(items = sampleItems(conversation, group = false, sends = sends)))
    }

    /** Change 018: where the owner cannot write, one line in place of the composer. */
    @Test
    fun notWritable() = rule.captureScreen("ConvNotWritable", setOf(Variant.Dark)) {
        val sends = SendState(writable = Writable.AdminsOnly)
        SampleConversationScreen(
            groupState.copy(items = sampleItems(SampleConversations.groupConversation, group = true, sends = sends)),
            composer = ComposerUi(writable = Writable.AdminsOnly)
        )
    }

    @Test
    fun convGroup() = rule.captureScreen(
        "ConvGroup",
        setOf(Variant.Dark, Variant.Light, Variant.Amoled, Variant.DarkLargeFont, Variant.DarkRtl)
    ) {
        SampleConversationScreen(groupState)
    }

    /** AC-21 and AC-22 (spec 022): two pins, the newer one over the chat, and their notices. */
    @Test
    fun pinned() = rule.captureScreen("ConvPinned", setOf(Variant.Dark, Variant.Light, Variant.DarkLargeFont)) {
        val at = SampleConversations.groupMessages[0].timeMs
        val pins = listOf(
            Pin("g4", at + 1, Long.MAX_VALUE, "Already packed them", emptyList(), byMe = true, by = null),
            Pin("g1", at, Long.MAX_VALUE, "text", emptyList(), byMe = false, by = SampleConversations.JONAS)
        )
        SampleConversationScreen(
            groupState.copy(
                items = sampleItems(SampleConversations.groupConversation, group = true, marks = Marks(pins = pins)),
                banner = BannerUi("g4", "Meet at the north lot, 7:00 sharp", 1, 2)
            )
        )
    }

    private fun upload(
        id: String,
        state: UploadState,
        kind: UploadKind = UploadKind.Photo,
        caption: String? = null
    ): PendingUpload {
        val name = "Trail map.pdf".takeIf { kind == UploadKind.Document }
        val media = UploadMedia("image/jpeg", 2_400_000L, name, 2, 1, null, null)
        val at = SampleConversations.mayaMessages.last().timeMs
        return PendingUpload(
            UploadId(
                id
            ),
            SampleConversations.maya.id, kind, media, caption, false, false, false, state, at
        )
    }

    private fun uploadsState(vararg uploads: PendingUpload) = mayaState.copy(
        items = sampleItems(SampleConversations.mayaConversation, false, marks = Marks(uploads = uploads.toList()))
    )

    /** AC-12 (spec 028): on their way, one after the other. */
    @Test
    fun uploads() = rule.captureScreen(
        "ConvUploads",
        setOf(Variant.Dark, Variant.Light, Variant.DarkLargeFont, Variant.DarkRtl)
    ) {
        SampleConversationScreen(
            uploadsState(
                upload("a", UploadState.Uploading(40), caption = "The view from *last time*"),
                upload("b", UploadState.Waiting),
                upload("c", UploadState.Waiting, UploadKind.Document)
            )
        )
    }

    @Test
    fun uploadsElsewhere() = rule.captureScreen("ConvUploadsOther", setOf(Variant.Dark)) {
        SampleConversationScreen(
            uploadsState(
                upload("a", UploadState.Failed(UploadFailure.Network)),
                upload("b", UploadState.Preparing, UploadKind.Video),
                upload("c", UploadState.WaitingForConnection)
            )
        )
    }

    /** AC-1 (spec 022), without the "+" of item 19. */
    @Test
    fun selection() = rule.captureScreen("ConvSelect", setOf(Variant.Dark, Variant.Light, Variant.DarkLargeFont)) {
        val actions = setOf(
            SelectionAction.Reply,
            SelectionAction.Forward,
            SelectionAction.Copy,
            SelectionAction.Star,
            SelectionAction.Pin,
            SelectionAction.Info,
            SelectionAction.Edit,
            SelectionAction.Delete,
            SelectionAction.SelectText
        )
        val selection = SelectionUi(setOf("m3"), actions, QuickBar("m3", outgoing = true, current = "❤️"), true)
        SampleConversationScreen(mayaState.copy(selection = selection))
    }

    /** Several selected, two of them starred and one on its way out, without a connection. */
    @Test
    fun selectionOfSeveral() = rule.captureScreen("ConvSelectSeveral", setOf(Variant.Dark)) {
        val marks = Marks(starred = setOf("m3", "m6"), removing = setOf("m1"))
        val selection =
            SelectionUi(
                setOf("m3", "m6"),
                setOf(
                    SelectionAction.Forward,
                    SelectionAction.Copy,
                    SelectionAction.Unstar,
                    SelectionAction.Delete
                ),
                null,
                false
            )
        SampleConversationScreen(
            mayaState.copy(
                items = sampleItems(SampleConversations.mayaConversation, false, marks = marks),
                selection = selection
            )
        )
    }

    @Test
    fun history() = rule.captureScreen("ConvHistory", setOf(Variant.Dark)) {
        val conversation =
            SampleConversations.mayaConversation.copy(archiveComplete = true, phone = PhoneHistory.NoAnswer)
        SampleConversationScreen(mayaState.copy(items = sampleItems(conversation, group = false)))
    }

    @Test
    fun empty() = rule.captureScreen("ConvEmpty", setOf(Variant.Dark)) {
        val conversation = Conversation(loaded = true, archiveComplete = true, phone = PhoneHistory.Loading)
        SampleConversationScreen(
            mayaState.copy(items = sampleItems(conversation, group = false), status = StatusLine.None, online = false)
        )
    }

    /** AC-1 (spec 028), with what is built: Gallery, Camera and Document. */
    @Test
    fun attachSheet() = rule.captureScreen("AttachSheet", setOf(Variant.Dark, Variant.Light)) {
        SampleConversationScreen(mayaState, composer = ComposerUi(attach = AttachPage.Share))
    }

    @Test
    fun attachCamera() = rule.captureScreen("AttachSheetCamera", setOf(Variant.Dark)) {
        SampleConversationScreen(mayaState, composer = ComposerUi(attach = AttachPage.Camera))
    }
}
