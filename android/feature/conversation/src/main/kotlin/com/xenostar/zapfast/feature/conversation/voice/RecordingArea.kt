package com.xenostar.zapfast.feature.conversation.voice

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.xenostar.zapfast.core.designsystem.component.Choice
import com.xenostar.zapfast.core.designsystem.component.ChoiceDialog
import com.xenostar.zapfast.core.designsystem.component.HoldLock
import com.xenostar.zapfast.core.designsystem.component.HoldStrip
import com.xenostar.zapfast.core.designsystem.component.PreviewLook
import com.xenostar.zapfast.core.designsystem.component.RecordingActions
import com.xenostar.zapfast.core.designsystem.component.RecordingPanel
import com.xenostar.zapfast.core.designsystem.haptics.rememberZapHaptics
import com.xenostar.zapfast.core.designsystem.motion.ZapSpeed
import com.xenostar.zapfast.core.designsystem.motion.zapSpatial
import com.xenostar.zapfast.feature.conversation.R
import com.xenostar.zapfast.feature.conversation.lengthText
import kotlinx.coroutines.launch

private const val MS = 1_000L
private const val GROWN = 1.3f
private val LockGap = 20.dp

/** What the recording in the composer's place does, from the screen to the view model. */
class RecordingCallbacks(
    /** Null where nothing records: the mic then reads as unavailable. */
    val onHold: ((HoldEvent) -> Unit)? = null,
    val onPanel: (PanelAction) -> Unit = {},
    val onAnswer: (Boolean) -> Unit = {},
    /** Back while there is a recording. */
    val onLeave: () -> Unit = {}
)

/** Where the held finger is; read while drawing. */
@Stable
internal class HoldPosition {
    private val cancelPart = mutableFloatStateOf(0f)
    private val lockPart = mutableFloatStateOf(0f)
    val cancel: () -> Float = { cancelPart.floatValue }
    val lock: () -> Float = { lockPart.floatValue }

    fun on(event: HoldEvent) {
        val moved = event as? HoldEvent.Moved
        cancelPart.floatValue = moved?.cancel ?: 0f
        lockPart.floatValue = moved?.lock ?: 0f
    }
}

@Composable
internal fun rememberHoldPosition(): HoldPosition = remember { HoldPosition() }

/** Over the message box while the mic is held; null otherwise. */
@Composable
internal fun holdCover(recording: RecordingUi, position: HoldPosition): (@Composable () -> Unit)? {
    val held = recording as? RecordingUi.Held ?: return null
    return { HoldStrip(lengthText((held.elapsedMs / MS).toInt()), position.cancel) }
}

/** The mic's size: larger under the finger. */
@Composable
internal fun micScale(recording: RecordingUi): Float {
    val scale by animateFloatAsState(
        if (recording is RecordingUi.Held) GROWN else 1f,
        zapSpatial(ZapSpeed.Fast),
        label = "mic"
    )
    return scale
}

/** The lock above the mic it is drawn with; it takes no room. */
@Composable
internal fun LockAbove(position: HoldPosition) = HoldLock(
    position.lock,
    Modifier.layout { measurable, constraints ->
        val lock = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
        layout(0, 0) { lock.place(-lock.width / 2, -lock.height - LockGap.roundToPx()) }
    }
)

/** The locked recording in the composer's place, with the card of the message it replies to on it. */
@Composable
internal fun RecordingArea(
    panel: RecordingUi.Panel,
    onPanel: (PanelAction) -> Unit,
    replyCard: (@Composable () -> Unit)?,
    modifier: Modifier = Modifier
) = Column(modifier.fillMaxWidth()) {
    if (replyCard != null) {
        Surface(
            Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, bottom = 4.dp),
            shape = RoundedCornerShape(CardRadius),
            color = MaterialTheme.colorScheme.surfaceContainerHighest
        ) { replyCard() }
    }
    RecordingPanel(
        lengthText((panel.elapsedMs / MS).toInt()),
        panel.bars,
        panel.recording,
        panel.canResume,
        panel.preview?.let { heard ->
            PreviewLook(heard.playing) {
                if (heard.durationMs > 0) heard.positionMs.toFloat() / heard.durationMs else 0f
            }
        },
        RecordingActions(
            { onPanel(PanelAction.Discard) },
            { onPanel(PanelAction.Preview) },
            { onPanel(PanelAction.Pause) },
            { onPanel(PanelAction.Resume) },
            { onPanel(PanelAction.Send) }
        )
    )
}

private val CardRadius = 22.dp

/** Back with a recording asks first; "Discard voice message?". */
@Composable
internal fun RecordingQuestion(recording: RecordingUi, question: Question?, callbacks: RecordingCallbacks) {
    BackHandler(enabled = recording != RecordingUi.None) { callbacks.onLeave() }
    if (question == null) return
    ChoiceDialog(
        stringResource(R.string.voice_discard_question),
        listOf(
            Choice(stringResource(R.string.voice_discard)) { callbacks.onAnswer(true) },
            Choice(stringResource(R.string.voice_keep)) { callbacks.onAnswer(false) }
        ),
        onDismiss = { callbacks.onAnswer(false) }
    )
}

/** What a recording does once: the haptics, the words, the phone's question, and leaving the chat. */
@Composable
internal fun RecorderEffects(
    recorder: RecordingController,
    microphone: MicPermission,
    snackbars: SnackbarHostState,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val haptics by rememberUpdatedState(rememberZapHaptics())
    val latestBack by rememberUpdatedState(onBack)
    val latestMicrophone by rememberUpdatedState(microphone)
    LaunchedEffect(recorder) {
        recorder.effects.collect { effect ->
            when (effect) {
                is VoiceEffect.Haptic -> haptics(effect.haptic)

                VoiceEffect.AskPermission -> latestMicrophone.ask()

                VoiceEffect.Leave -> latestBack()

                // On its own: the next haptic must not wait until the words are gone.
                is VoiceEffect.Say -> launch {
                    val settings = resources.getString(R.string.voice_settings).takeIf { effect.settings }
                    val answer = snackbars.showSnackbar(resources.getString(effect.words), settings)
                    if (answer == SnackbarResult.ActionPerformed) context.startActivity(appSettings(context))
                }
            }
        }
    }
}
