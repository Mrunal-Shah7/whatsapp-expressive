package com.xenostar.zapfast.sample

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.xenostar.zapfast.core.designsystem.component.AttachPage
import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.ChatMessage
import com.xenostar.zapfast.core.model.MessageContent
import com.xenostar.zapfast.core.model.Reaction
import com.xenostar.zapfast.core.model.Receipt
import com.xenostar.zapfast.core.model.isSound
import com.xenostar.zapfast.core.samples.SampleChats
import com.xenostar.zapfast.core.samples.SampleConversations
import com.xenostar.zapfast.feature.conversation.BubbleActions
import com.xenostar.zapfast.feature.conversation.ComposerCallbacks
import com.xenostar.zapfast.feature.conversation.ComposerController
import com.xenostar.zapfast.feature.conversation.ComposerUi
import com.xenostar.zapfast.feature.conversation.ConversationScreen
import com.xenostar.zapfast.feature.conversation.ConversationUiState
import com.xenostar.zapfast.feature.conversation.OpenAt
import com.xenostar.zapfast.feature.conversation.Session
import com.xenostar.zapfast.feature.conversation.StatusLine
import com.xenostar.zapfast.feature.conversation.send.SendPage
import java.time.Clock
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch

private const val STEP_MS = 1_000L

/**
 * A made-up chat that things happen in (change 025), Maya's or, with [group], the hiking crew's. [on] takes the names
 * adb sends; what is typed or sent stays here and is forgotten on close.
 */
// Its functions are what can happen in a chat, one each.
@Suppress("TooManyFunctions")
internal class SampleConversation(private val group: Boolean, picks: () -> List<SendPage> = { emptyList() }) {
    private var messages by mutableStateOf(
        if (group) {
            SampleConversations.groupMessages
        } else {
            SampleConversations.mayaOlder + SampleConversations.mayaMessages
        }
    )
    private var typing by mutableStateOf(false)
    private var added = 0

    val title = if (group) SampleConversations.hikingCrew.name else "Maya Rodriguez"
    val id = (if (group) SampleConversations.hikingCrew else SampleConversations.maya).id.value
    var composer by mutableStateOf(ComposerUi())
        private set
    val failures = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val selection = SampleSelection({ messages }, { messages = it }, ::reply, ::edit)

    val sending =
        SampleSending(ChatId(id), picks) { message, content -> add(own("").copy(id = message, content = content)) }

    val items by derivedStateOf {
        val sample = if (group) SampleConversations.groupConversation else SampleConversations.mayaConversation
        val typist = if (typing) SampleConversations.JONAS to "Jonas" else null
        sampleItems(sample.copy(messages = messages), group, typist, selection.marks.copy(uploads = sending.uploads))
    }

    fun state(chatId: String, title: String) = ConversationUiState(
        title = title,
        avatarId = chatId,
        group = group,
        online = !group,
        status = if (typing) {
            StatusLine.Typing("Jonas")
        } else if (group) {
            StatusLine.None
        } else {
            StatusLine.Online
        },
        items = items,
        openAt = OpenAt.Newest,
        loaded = true,
        // Always on screen: only what is asked for happens here.
        session = Session(1, 0L)
    )

    /** Makes [event] happen; an unknown name does nothing. */
    suspend fun on(event: String) {
        when (event) {
            "message" -> {
                typing = false
                receive("Just packed the maps, see you there")
            }

            "three" -> receive("One more thing", "Bring a rain jacket", "The forecast changed again")

            "own" -> add(own("On my way"))

            "typing" -> if (group) typing = true

            "react" -> {
                react("👍")
                delay(STEP_MS)
                react("❤️", "👍")
            }

            "preview" -> preview()

            "fail" -> fail()

            "uploads" -> sending.showStates()
        }
    }

    private fun receive(vararg lines: String) {
        val sender = if (group) SampleConversations.JONAS else SampleConversations.MAYA
        messages = messages + lines.map { message(it, sender) }
    }

    private fun own(text: String, receipt: Receipt = Receipt.Sent) =
        message(text, SampleConversations.OWN_ID).copy(fromMe = true, receipt = receipt)

    private fun add(new: ChatMessage) {
        messages = messages + new
    }

    private fun message(text: String, sender: String): ChatMessage = messages.last().copy(
        id = "added${added++}",
        sender = sender,
        senderName = null,
        fromMe = false,
        timeMs = SampleChats.NOW.toEpochMilli() + added * STEP_MS,
        content = MessageContent.Text(text),
        receipt = Receipt.None,
        quote = null,
        reactions = emptyList(),
        mentions = emptyList()
    )

    private fun react(vararg emoji: String) {
        val reactions = emoji.mapIndexed { i, one -> Reaction("reactor$i", fromMe = false, emoji = one) }
        messages = messages.dropLast(1) + messages.last().copy(reactions = reactions)
    }

    private suspend fun preview() {
        val card = SampleConversations.trailCard
        type(TextFieldValue(card.url, TextRange(card.url.length)))
        composer = composer.copy(preview = ComposerUi.PreviewUi.Loading(card.url))
        delay(STEP_MS)
        if (composer.preview != null) composer = composer.copy(preview = ComposerUi.PreviewUi.Shown(card))
    }

    private suspend fun fail() {
        val message = own("Can you hear me?", Receipt.Pending)
        add(message)
        delay(STEP_MS)
        messages = messages.map { if (it.id == message.id) it.copy(receipt = Receipt.Failed) else it }
        failures.tryEmit(Unit)
    }

    fun type(value: TextFieldValue) {
        composer = composer.copy(value = value, canSend = value.text.isNotBlank())
    }

    fun send(): Boolean? {
        val text = composer.value.text.trim()
        if (text.isEmpty()) return null
        val editing = composer.mode as? ComposerUi.Mode.Edit
        composer = ComposerUi()
        if (editing == null) {
            add(own(text))
        } else {
            messages = messages.map { if (it.id == editing.id) it.copy(content = MessageContent.Text(text)) else it }
        }
        return true
    }

    fun reply(message: ChatMessage) {
        val media = message.content as? MessageContent.Media
        val mode = ComposerUi.Mode.Reply(
            message.id,
            sampleSender(message),
            ComposerController.summaryOf(message),
            media?.kind,
            media?.takeIf { it.kind.isSound }?.attachment?.seconds
        )
        composer = composer.copy(mode = mode)
    }

    private fun edit(message: ChatMessage) {
        val text = (message.content as? MessageContent.Text)?.text ?: return
        type(TextFieldValue(text, TextRange(text.length)))
        composer = composer.copy(mode = ComposerUi.Mode.Edit(message.id, text))
    }

    fun closeCard() {
        composer = if (composer.mode is ComposerUi.Mode.Edit) {
            ComposerUi()
        } else {
            composer.copy(mode = ComposerUi.Mode.Normal)
        }
    }

    fun attach(page: AttachPage?) {
        composer = composer.copy(attach = page)
    }

    /** Files are "picked": the send preview opens with what was typed as the first one's caption. */
    fun pick() {
        attach(null)
        sending.pick(composer.value.text)
    }

    /** What was typed went with the files. */
    fun clear() {
        composer = ComposerUi()
    }

    fun closePreview() {
        composer = composer.copy(preview = null)
    }
}

/** The real conversation screen on [chat], under the id and name it was opened with. */
@Composable
internal fun SampleConversationPage(
    chat: SampleConversation,
    events: Flow<String>,
    onExit: () -> Unit,
    chatId: String = chat.id,
    title: String = chat.title
) {
    LaunchedEffect(chat, events) { events.collect { launch { chat.on(it) } } }
    val selected by chat.selection.controller.state.collectAsState()
    chat.selection.forwarding?.let { ids ->
        SampleForwardPage(ids.size) { chat.selection.forwarding = null }
        return
    }
    chat.selection.info?.let { message ->
        SampleInfoPage(chat, message) { chat.selection.info = null }
        return
    }
    val scope = rememberCoroutineScope()
    ConversationScreen(
        state = chat.selection.on(chat.state(chatId, title), selected),
        chatId = chatId,
        is24Hour = true,
        onBack = onExit,
        onTopReached = {},
        onTryAgain = {},
        onJump = {},
        onScrolledAway = {},
        onAtBottom = {},
        zone = SampleChats.ZONE,
        clock = Clock.fixed(SampleChats.NOW, SampleChats.ZONE),
        composer = chat.composer,
        composerCallbacks =
            ComposerCallbacks(
                onValueChange = chat::type,
                onSend = chat::send,
                onCancel = chat::closeCard,
                onClosePreview = chat::closePreview,
                onAttach = chat::attach
            ),
        attach = chat.attachActions(),
        bubbleActions = BubbleActions(
            onReply = chat::reply,
            onSelect = { chat.selection.toggle(it.id) },
            onDelete = chat.selection::ask,
            onQuoteTap = chat.selection::goToQuote,
            onReactionsTap = chat.selection::whoReacted,
            onCancelUpload = chat.sending::cancel,
            onRetryUpload = { scope.launch { chat.sending.carry(it) } }
        ),
        selectionCallbacks = chat.selection.callbacks,
        onJumped = chat.selection::jumped,
        failures = chat.failures
    )
    SampleSendPreview(chat)
}
