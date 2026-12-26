package com.xenostar.zapfast.feature.conversation.info

import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.xenostar.zapfast.core.designsystem.component.DoodleBackground
import com.xenostar.zapfast.core.designsystem.expressive.SegmentRow
import com.xenostar.zapfast.core.designsystem.expressive.SegmentedRows
import com.xenostar.zapfast.core.designsystem.expressive.ZapIconButton
import com.xenostar.zapfast.core.designsystem.generated.ZapIcon
import com.xenostar.zapfast.core.designsystem.generated.ZapIcons
import com.xenostar.zapfast.core.designsystem.icons.painter
import com.xenostar.zapfast.core.model.MessageRef
import com.xenostar.zapfast.core.model.ReceiptKind
import com.xenostar.zapfast.feature.conversation.ConvBubble
import com.xenostar.zapfast.feature.conversation.ConvFormats
import com.xenostar.zapfast.feature.conversation.ConvItem
import com.xenostar.zapfast.feature.conversation.R
import com.xenostar.zapfast.feature.conversation.bubbleDescription
import com.xenostar.zapfast.feature.conversation.bubbleWords
import com.xenostar.zapfast.feature.conversation.mediaSpoken
import com.xenostar.zapfast.feature.conversation.voice.isUnplayed
import java.time.Clock
import java.time.ZoneId

private val PreviewShape = RoundedCornerShape(28.dp)
private val PreviewHeight = 150.dp

/** Who got the message [ref] (DESIGN MessageInfo), with its view model; it closes with the message. */
@Composable
fun MessageInfoRoute(ref: MessageRef, onBack: () -> Unit) {
    val viewModel = hiltViewModel<MessageInfoViewModel, MessageInfoViewModel.Factory> { it.create(ref) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val latestBack by rememberUpdatedState(onBack)
    LaunchedEffect(state.closed) { if (state.closed) latestBack() }
    MessageInfoScreen(state, DateFormat.is24HourFormat(LocalContext.current), onBack)
}

/** The message on its card, then a list for each state of it (DESIGN MessageInfo). */
@Composable
fun MessageInfoScreen(
    state: InfoUiState,
    is24Hour: Boolean,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    zone: ZoneId = ZoneId.systemDefault(),
    clock: Clock = Clock.systemDefaultZone()
) {
    val colors = MaterialTheme.colorScheme
    val locale = LocalConfiguration.current.locales[0]
    val today = stringResource(R.string.conv_today)
    val yesterday = stringResource(R.string.conv_yesterday)
    val formats = remember(locale, is24Hour, today, yesterday) { ConvFormats(locale, is24Hour, today, yesterday) }
    val now = remember(state) { clock.millis() }
    val moment = { ms: Long -> formats.moment(ms, now, zone) }
    Column(modifier.fillMaxSize().background(colors.background)) {
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().heightIn(min = 72.dp).padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ZapIconButton(ZapIcons.ArrowBack, stringResource(R.string.conv_back), onBack, tint = colors.onSurface)
            Text(
                stringResource(R.string.info_title),
                Modifier.padding(horizontal = 12.dp).semantics { heading() },
                style = MaterialTheme.typography.titleLarge,
                color = colors.onSurface
            )
        }
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            state.bubble?.let { Preview(it, formats.time(it.message.timeMs, zone)) }
            when (val receipts = state.receipts) {
                is InfoReceipts.Group -> GroupReceipts(receipts, moment)

                is InfoReceipts.Direct -> SegmentedRows(
                    listOf(
                        fact(R.string.info_read_at, receipts.readMs, moment),
                        fact(R.string.info_delivered_at, receipts.deliveredMs, moment)
                    )
                )

                null -> Unit
            }
        }
    }
}

@Composable
private fun Preview(item: ConvItem.Bubble, time: String) {
    val spoken = mediaSpoken(item.message.id, item.message.content, item.message.isUnplayed())
    val description = bubbleDescription(item, time, bubbleWords(), spoken)
    Box(Modifier.fillMaxWidth().clip(PreviewShape).background(MaterialTheme.colorScheme.surfaceContainerLow)) {
        DoodleBackground(enabled = true, offsetY = { 0f }, modifier = Modifier.matchParentSize()) {}
        Box(
            Modifier.fillMaxWidth().heightIn(min = PreviewHeight).padding(16.dp),
            contentAlignment = Alignment.CenterEnd
        ) {
            // Nothing opens from here: it is only shown.
            ConvBubble(item.copy(replyable = false), time, description, inert = true)
        }
    }
}

@Composable
private fun GroupReceipts(receipts: InfoReceipts.Group, moment: (Long) -> String) {
    val sections = receipts.sections ?: return
    if (sections.isEmpty()) {
        Text(
            stringResource(R.string.info_none),
            Modifier.padding(horizontal = 8.dp),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
    val unknown = stringResource(R.string.info_unknown)
    sections.forEach { section ->
        SectionTitle(section)
        SegmentedRows(section.people.map { SegmentRow(it.name, it.timeMs?.let(moment) ?: unknown, avatar = it.id) })
    }
}

@Composable
private fun SectionTitle(section: InfoSection) {
    val colors = MaterialTheme.colorScheme
    val (icon: ZapIcon, words) = when (section.kind) {
        ReceiptKind.Played -> ZapIcons.PlayArrow to R.string.info_played
        ReceiptKind.Read -> ZapIcons.DoneAll to R.string.info_read
        ReceiptKind.Delivered -> ZapIcons.DoneAll to R.string.info_delivered
        ReceiptKind.Waiting -> ZapIcons.Schedule to R.string.info_waiting
    }
    val read = section.kind == ReceiptKind.Read || section.kind == ReceiptKind.Played
    Row(
        Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) { heading() }
            .padding(start = 12.dp, end = 12.dp, top = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val tint = if (read) colors.primary else colors.onSurfaceVariant
        Icon(icon.painter(), null, Modifier.size(20.dp), tint = tint)
        Text(
            stringResource(words),
            Modifier.weight(1f),
            style = MaterialTheme.typography.titleSmall,
            color = if (read) colors.primary else colors.onSurface
        )
        Text(
            section.people.size.toString(),
            style = MaterialTheme.typography.labelLarge,
            color = colors.onSurfaceVariant
        )
    }
}

@Composable
private fun fact(words: Int, timeMs: Long?, moment: (Long) -> String) =
    SegmentRow(stringResource(words), timeMs?.let(moment) ?: stringResource(R.string.info_unknown))
