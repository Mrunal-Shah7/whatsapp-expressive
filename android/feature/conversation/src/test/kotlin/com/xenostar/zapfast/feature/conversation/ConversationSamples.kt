package com.xenostar.zapfast.feature.conversation

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.xenostar.zapfast.core.data.Conversation
import com.xenostar.zapfast.core.data.Names
import com.xenostar.zapfast.core.data.media.FileSharer
import com.xenostar.zapfast.core.data.media.Handover
import com.xenostar.zapfast.core.data.media.MediaSaver
import com.xenostar.zapfast.core.data.media.SaveResult
import com.xenostar.zapfast.core.data.upload.CameraFiles
import com.xenostar.zapfast.core.data.upload.HdSwitch
import com.xenostar.zapfast.core.data.upload.MediaSent
import com.xenostar.zapfast.core.data.upload.SendDrafts
import com.xenostar.zapfast.core.model.ChatMessage
import com.xenostar.zapfast.core.model.MessageContent
import com.xenostar.zapfast.core.model.markup.MarkupMention
import com.xenostar.zapfast.core.model.markup.parseMarkup
import com.xenostar.zapfast.core.samples.SampleChats
import com.xenostar.zapfast.core.samples.SampleConversations
import com.xenostar.zapfast.core.testing.FakeCameraFiles
import com.xenostar.zapfast.core.testing.FakeSendDrafts
import com.xenostar.zapfast.core.testing.FakeSendQualityStore
import com.xenostar.zapfast.feature.conversation.attach.Attaching
import com.xenostar.zapfast.feature.conversation.voice.Question
import com.xenostar.zapfast.feature.conversation.voice.RecordingCallbacks
import com.xenostar.zapfast.feature.conversation.voice.RecordingUi
import com.xenostar.zapfast.feature.conversation.voice.VoiceUi
import java.time.Clock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers

internal val sampleNames =
    Names(SampleConversations.contacts, setOf(SampleConversations.OWN_ID), "You", "Unknown") { "+$it" }

private fun spans(message: ChatMessage) = when (val content = message.content) {
    is MessageContent.Text ->
        parseMarkup(content.text, message.mentions.map { MarkupMention(it.user, sampleNames.mention(it)) })

    is MessageContent.Interactive -> parseMarkup(content.text)

    else -> emptyList()
}

/** The mock's rows for [conversation], as the view model builds them. */
// The samples name each input of `items`; a holder would hide which one a test changes.
@Suppress("LongParameterList")
internal fun sampleItems(
    conversation: Conversation,
    group: Boolean,
    typist: Pair<String, String>? = null,
    dividerId: String? = null,
    unread: Int = 0,
    sends: SendState = SendState(),
    marks: Marks = Marks()
) = items(
    conversation,
    dividerId,
    unread,
    group,
    typist,
    sampleNames,
    SampleChats.ZONE,
    spans = ::spans,
    captionSpans = { _, caption -> parseMarkup(caption) },
    sends = sends,
    marks = marks
)

/** Conv: Maya, online (DESIGN §12). */
internal val mayaState =
    ConversationUiState(
        title = "Maya Rodriguez",
        avatarId = SampleConversations.maya.id.value,
        online = true,
        status = StatusLine.Online,
        items = sampleItems(SampleConversations.mayaConversation, group = false),
        openAt = OpenAt.Newest,
        loaded = true
    )

/** ConvGroup: the hiking crew with Jonas typing (DESIGN §12). */
internal val groupState =
    ConversationUiState(
        title = SampleConversations.hikingCrew.name,
        avatarId = SampleConversations.hikingCrew.id.value,
        group = true,
        status = StatusLine.Typing("Jonas"),
        items = sampleItems(
            SampleConversations.groupConversation,
            group = true,
            typist =
                SampleConversations.JONAS to "Jonas"
        ),
        openAt = OpenAt.Newest,
        loaded = true
    )

private val sampleClock: Clock = Clock.fixed(SampleChats.NOW, SampleChats.ZONE)

@Composable
internal fun SampleConversationScreen(
    state: ConversationUiState,
    listState: LazyListState = rememberLazyListState(),
    onTopReached: () -> Unit = {},
    onTryAgain: () -> Unit = {},
    onJump: () -> Unit = {},
    onBack: () -> Unit = {},
    composer: ComposerUi = ComposerUi(),
    composerCallbacks: ComposerCallbacks = ComposerCallbacks(),
    bubbleActions: BubbleActions = BubbleActions(),
    media: MediaUi = MediaUi(),
    rises: Rises = remember { Rises() },
    selectionCallbacks: SelectionCallbacks = SelectionCallbacks(),
    onJumped: () -> Unit = {},
    voice: VoiceUi = VoiceUi(),
    recording: RecordingUi = RecordingUi.None,
    question: Question? = null,
    recordingCallbacks: RecordingCallbacks = RecordingCallbacks()
) = ConversationScreen(
    state = state,
    chatId = state.avatarId,
    is24Hour = true,
    onBack = onBack,
    onTopReached = onTopReached,
    onTryAgain = onTryAgain,
    onJump = onJump,
    onScrolledAway = {},
    onAtBottom = {},
    listState = listState,
    zone = SampleChats.ZONE,
    clock = sampleClock,
    composer = composer,
    composerCallbacks = composerCallbacks,
    bubbleActions = bubbleActions,
    media = media,
    voice = voice,
    recording = recording,
    question = question,
    recordingCallbacks = recordingCallbacks,
    rises = rises,
    selectionCallbacks = selectionCallbacks,
    onJumped = onJumped
)

/** What a chat needs to attach files, on fakes. */
internal fun attaching(
    drafts: SendDrafts = FakeSendDrafts(),
    camera: CameraFiles = FakeCameraFiles(),
    sent: MediaSent = MediaSent()
) = Attaching(drafts, HdSwitch(FakeSendQualityStore(), CoroutineScope(Dispatchers.Unconfined)), camera, sent)

/** Save and Share that work, unless told otherwise. */
internal fun keeping(
    saver: MediaSaver = MediaSaver { _, _, _, _, _ -> SaveResult.Saved("Pictures/ZapFast") },
    sharer: FileSharer = FileSharer { _, _, _ -> Handover.Chooser }
) = FileKeeper(saver, sharer)
