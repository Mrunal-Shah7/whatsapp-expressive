package com.xenostar.zapfast.feature.mediaviewer

import android.app.Activity
import android.content.pm.ActivityInfo
import androidx.activity.ComponentActivity
import androidx.annotation.OptIn
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.lifecycle.Lifecycle
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.data.PipParams
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme
import kotlinx.coroutines.flow.MutableSharedFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Records the haptics the player asks for. */
private class RecordingHaptics : HapticFeedback {
    val played = mutableListOf<HapticFeedbackType>()

    override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
        played += hapticFeedbackType
    }
}

/**
 * AC-7, AC-10 and AC-11 (spec 019, "The player"): the buttons on a real player with no file behind it, which keeps the
 * position, speed, volume and play state it is given.
 */
@OptIn(UnstableApi::class)
@RunWith(AndroidJUnit4::class)
class PlayerPageTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var playback: VideoPlayback
    private val haptics = RecordingHaptics()
    private val pips = mutableListOf<PipParams?>()
    private val playPause = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    private var openedWith = 0
    private var active by mutableStateOf(true)
    private var controls by mutableStateOf(true)

    private fun show(opened: Boolean = true, startMs: Long = START) {
        rule.setContent {
            CompositionLocalProvider(LocalOnPlayback provides { playback = it }, LocalHapticFeedback provides haptics) {
                ZapTheme {
                    PlayerPage(
                        path = "/missing/v.mp4",
                        opened = opened,
                        startMs = startMs,
                        controls = controls,
                        onControls = { controls = it },
                        hooks = PlayerHooks(
                            onPip = { pips += it },
                            onCantPlay = { openedWith++ },
                            playPause = playPause
                        ),
                        pipActive = false,
                        active = active
                    )
                }
            }
        }
        rule.waitForIdle()
    }

    private fun tap(label: String) = rule.onNodeWithContentDescription(label).performClick()

    @Test
    fun startsWhereInlinePlaybackWas() {
        show()
        assertEquals(START, playback.player.currentPosition)
        assertTrue(playback.player.playWhenReady)
    }

    @Test
    fun aVideoSwipedToWaitsForPlay() {
        show(opened = false)
        assertFalse(playback.player.playWhenReady)
        assertEquals(0L, playback.player.currentPosition)
    }

    /** Phone check of change 019: the sound played on after the picture-in-picture window was closed. */
    @Test
    fun leavingTheScreenStopsTheVideo() {
        show()
        rule.activityRule.scenario.moveToState(Lifecycle.State.STARTED)
        assertTrue("picture-in-picture only pauses the activity", playback.player.playWhenReady)
        rule.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        assertFalse(playback.player.playWhenReady)
    }

    @Test
    fun speedStepsAndReadsItsWords() {
        show()
        for ((words, next) in listOf("1" to 1.5f, "1.5" to 2f, "2" to 0.5f, "0.5" to 1f)) {
            tap("Speed $words times")
            assertEquals(next, playback.player.playbackParameters.speed)
        }
    }

    @Test
    fun tenSecondsBackAndForward() {
        show()
        tap("Forward 10 seconds")
        assertEquals(START + TEN, playback.player.currentPosition)
        tap("Back 10 seconds")
        tap("Back 10 seconds")
        assertEquals(START - TEN, playback.player.currentPosition)
    }

    @Test
    fun muteAndUnmute() {
        show()
        tap("Mute")
        assertEquals(0f, playback.player.volume)
        tap("Unmute")
        assertEquals(1f, playback.player.volume)
        // Spec 023: sound off, then on; play, pause and skips stay silent.
        tap("Forward 10 seconds")
        assertEquals(listOf(HapticFeedbackType.ToggleOff, HapticFeedbackType.ToggleOn), haptics.played)
    }

    @Test
    fun rotateTurnsTheScreenAndBack() {
        show()
        val activity: Activity = rule.activity
        tap("Rotate")
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE, activity.requestedOrientation)
        tap("Rotate")
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT, activity.requestedOrientation)
    }

    /** Review of change 019: the 250 ms tick put the bar back under the finger, and the seek could be lost. */
    @Test
    fun theVideoFollowsTheFingerAndTheTickWaits() {
        show()
        rule.runOnIdle {
            playback.seek(SOUGHT)
            assertEquals("the video follows", SOUGHT, playback.player.currentPosition)
            playback.player.seekTo(0)
            playback.tick()
            assertEquals("the bar stays under the finger", SOUGHT, playback.position)
            playback.seek(SOUGHT + 1)
            playback.seekFinished()
            assertEquals(SOUGHT + 1, playback.player.currentPosition)
            assertFalse(playback.player.isScrubbingModeEnabled)
        }
    }

    @Test
    fun theSeekBarIsASlider() {
        show()
        val bar = SemanticsMatcher("slider") {
            it.config.getOrElseNullable(SemanticsProperties.ProgressBarRangeInfo) { null } is ProgressBarRangeInfo &&
                SemanticsActions.SetProgress in it.config
        }
        rule.onNode(bar).performSemanticsAction(SemanticsActions.SetProgress) { it(0f) }
        rule.runOnIdle { assertEquals(0L, playback.player.currentPosition) }
    }

    /** Review of change 019: Media3 plays on by itself after a call; the spec wants it to stay paused. */
    @Test
    fun aCallPausesForGood() {
        show()
        rule.runOnIdle {
            playback.onPlaybackSuppressionReasonChanged(
                Player.PLAYBACK_SUPPRESSION_REASON_TRANSIENT_AUDIO_FOCUS_LOSS
            )
            assertFalse(playback.player.playWhenReady)
        }
    }

    @Test
    fun anUnplayableVideoOffersOpenWith() {
        show()
        // The file does not exist: the player's own error comes in its time, and would take the place of these.
        rule.waitUntil(ERROR_MS) { playback.player.playerError != null }
        for (code in listOf(
            PlaybackException.ERROR_CODE_DECODING_FAILED,
            PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED
        )) {
            rule.runOnIdle { playback.onPlayerError(PlaybackException("", null, code)) }
            rule.onNodeWithText("This video can't be played here").assertExists()
        }
        rule.onNodeWithText("Open with").performClick()
        assertEquals(1, openedWith)
        rule.onNodeWithContentDescription("Mute").assertDoesNotExist()
    }

    /** Review of change 019: a neighbouring page spoke for the playing one and turned picture-in-picture off. */
    @Test
    fun onlyTheActivePageSpeaksToTheWindow() {
        active = false
        show(opened = false)
        playPause.tryEmit(Unit)
        rule.waitForIdle()
        assertTrue(pips.isEmpty())
        assertFalse(playback.player.playWhenReady)
        active = true
        rule.waitForIdle()
        assertEquals(PipParams(playing = false, width = 1, height = 1), pips.last())
        playPause.tryEmit(Unit)
        rule.waitForIdle()
        assertTrue(playback.player.playWhenReady)
        active = false
        rule.waitForIdle()
        assertFalse("swiped away, it pauses", playback.player.playWhenReady)
        assertNull("it never clears the window", pips.firstOrNull { it == null })
    }

    /** Found while fixing the review's points: once hidden, nothing brought the controls back. */
    @Test
    fun aTapOnThePictureShowsAndHidesTheControls() {
        controls = false
        show()
        rule.onNodeWithContentDescription("Mute").assertDoesNotExist()
        rule.runOnIdle { controls = false }
        rule.onNode(isRoot()).performClick()
        rule.waitForIdle()
        assertTrue(controls)
        rule.onNodeWithContentDescription("Mute").assertExists()
    }

    private companion object {
        const val ERROR_MS = 5_000L
        const val START = 30_000L
        const val TEN = 10_000L
        const val SOUGHT = 55_000L
    }
}
