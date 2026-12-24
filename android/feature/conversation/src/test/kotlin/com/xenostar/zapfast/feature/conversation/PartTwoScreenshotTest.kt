package com.xenostar.zapfast.feature.conversation

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.model.ChatPicker
import com.xenostar.zapfast.core.model.PickerRow
import com.xenostar.zapfast.core.model.ReceiptKind
import com.xenostar.zapfast.core.samples.SampleChats
import com.xenostar.zapfast.core.samples.SampleConversations
import com.xenostar.zapfast.core.testing.Variant
import com.xenostar.zapfast.core.testing.captureZap
import com.xenostar.zapfast.core.testing.setAnimatorScale
import com.xenostar.zapfast.feature.conversation.forward.ForwardCallbacks
import com.xenostar.zapfast.feature.conversation.forward.ForwardScreen
import com.xenostar.zapfast.feature.conversation.forward.ForwardUiState
import com.xenostar.zapfast.feature.conversation.info.InfoPerson
import com.xenostar.zapfast.feature.conversation.info.InfoReceipts
import com.xenostar.zapfast.feature.conversation.info.InfoSection
import com.xenostar.zapfast.feature.conversation.info.InfoUiState
import com.xenostar.zapfast.feature.conversation.info.MessageInfoScreen
import java.time.Clock
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val HEIGHT = 844

/** Spec 022, part 2: the forward screen and message info (DESIGN Forward, MessageInfo), on made-up chats. */
@RunWith(AndroidJUnit4::class)
class PartTwoScreenshotTest {
    @get:Rule
    val rule = createComposeRule()

    @Before
    fun still() = setAnimatorScale(0f)

    @After
    fun restore() = setAnimatorScale(1f)

    private fun capture(name: String, variants: Set<Variant>, content: @Composable () -> Unit) =
        rule.captureZap(name, variants, heightDp = HEIGHT, content = content)

    private val rows = SampleConversations.chats.map { chat ->
        PickerRow(chat.id, chat.name, chat.members.size.takeIf { it > 0 })
    }
    private val two = ChatPicker(rows, ticked = rows.take(3).map { it.id }.filterIndexed { i, _ -> i != 1 }, cap = 5)

    @Composable
    private fun Forward(state: ForwardUiState) = ForwardScreen(state, ForwardCallbacks())

    @Test
    fun forward() = capture("Forward", setOf(Variant.Dark, Variant.Light, Variant.DarkLargeFont)) {
        Forward(ForwardUiState(two, messages = 1, labelled = true, online = true))
    }

    @Test
    fun forwardSearch() = capture("ForwardSearch", setOf(Variant.Dark)) {
        Forward(ForwardUiState(two.search("ma"), searching = true, messages = 3, online = false))
    }

    private val g4 = sampleItems(SampleConversations.groupConversation, group = true)
        .filterIsInstance<ConvItem.Bubble>().first { it.message.id == "g4" }

    private fun person(id: String, minutesAgo: Long?) = InfoPerson(
        id,
        sampleNames.display(id),
        minutesAgo?.let { SampleChats.NOW.toEpochMilli() - it * 60_000L }
    )

    @Composable
    private fun Info(receipts: InfoReceipts) = MessageInfoScreen(
        InfoUiState(SampleConversations.hikingCrew.id.value, g4, receipts),
        is24Hour = true,
        onBack = {},
        zone = SampleChats.ZONE,
        clock = Clock.fixed(SampleChats.NOW, SampleChats.ZONE)
    )

    @Test
    fun infoInAGroup() = capture("MessageInfo", setOf(Variant.Dark, Variant.Light, Variant.DarkLargeFont)) {
        Info(
            InfoReceipts.Group(
                listOf(
                    InfoSection(
                        ReceiptKind.Read,
                        listOf(person(SampleConversations.NINA, 14), person(SampleConversations.JONAS, 1_500))
                    ),
                    InfoSection(ReceiptKind.Delivered, listOf(person(SampleConversations.SAM, 15))),
                    InfoSection(ReceiptKind.Waiting, listOf(person(SampleConversations.MAYA, null)))
                )
            )
        )
    }

    @Test
    fun infoWithOnePerson() = capture("MessageInfoDirect", setOf(Variant.Dark, Variant.Light)) {
        Info(InfoReceipts.Direct(readMs = null, deliveredMs = SampleChats.NOW.toEpochMilli() - 60_000L))
    }

    @Test
    fun infoWithoutReceipts() = capture("MessageInfoNone", setOf(Variant.Dark)) {
        Info(InfoReceipts.Group(emptyList()))
    }
}
