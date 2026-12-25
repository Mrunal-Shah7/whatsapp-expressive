package com.xenostar.zapfast.sample

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.xenostar.zapfast.core.model.ChatMessage
import com.xenostar.zapfast.core.model.ChatPicker
import com.xenostar.zapfast.core.model.PickerRow
import com.xenostar.zapfast.core.model.ReceiptKind
import com.xenostar.zapfast.core.samples.SampleChats
import com.xenostar.zapfast.core.samples.SampleConversations
import com.xenostar.zapfast.feature.conversation.ConvItem
import com.xenostar.zapfast.feature.conversation.forward.ForwardCallbacks
import com.xenostar.zapfast.feature.conversation.forward.ForwardScreen
import com.xenostar.zapfast.feature.conversation.forward.ForwardUiState
import com.xenostar.zapfast.feature.conversation.info.InfoPerson
import com.xenostar.zapfast.feature.conversation.info.InfoReceipts
import com.xenostar.zapfast.feature.conversation.info.InfoSection
import com.xenostar.zapfast.feature.conversation.info.InfoUiState
import com.xenostar.zapfast.feature.conversation.info.MessageInfoScreen
import java.time.Clock

private const val SAMPLE_CAP = 5

/** Choosing where [messages] made-up messages go (change 022); sending closes it, and nothing leaves the phone. */
@Composable
internal fun SampleForwardPage(messages: Int, onDone: () -> Unit) {
    val rows = remember {
        SampleConversations.chats.map { chat -> PickerRow(chat.id, chat.name, chat.members.size.takeIf { it > 0 }) }
    }
    var picker by remember { mutableStateOf(ChatPicker(rows, cap = SAMPLE_CAP)) }
    var searching by remember { mutableStateOf(false) }
    BackHandler(onBack = onDone)
    ForwardScreen(
        ForwardUiState(picker, searching, messages, labelled = true, online = true),
        ForwardCallbacks(
            onClose = onDone,
            onToggle = { picker = picker.toggle(it).first },
            onSearching = {
                searching = it
                if (!it) picker = picker.search("")
            },
            onSearch = { picker = picker.search(it) },
            onSend = onDone
        )
    )
}

/** Who got a made-up message (change 022). */
@Composable
internal fun SampleInfoPage(chat: SampleConversation, message: ChatMessage, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val bubble = chat.items.filterIsInstance<ConvItem.Bubble>().firstOrNull { it.message.id == message.id }
    val sections = listOf(
        InfoSection(ReceiptKind.Read, listOf(person(SampleConversations.NINA, message.timeMs))),
        InfoSection(ReceiptKind.Delivered, listOf(person(SampleConversations.JONAS, message.timeMs)))
    )
    MessageInfoScreen(
        InfoUiState(chat.id, bubble, InfoReceipts.Group(sections)),
        is24Hour = true,
        onBack = onBack,
        zone = SampleChats.ZONE,
        clock = Clock.fixed(SampleChats.NOW, SampleChats.ZONE)
    )
}

private fun person(id: String, timeMs: Long) = InfoPerson(id, sampleName(id), timeMs)
