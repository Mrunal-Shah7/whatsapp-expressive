package com.xenostar.zapfast.sample

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import com.xenostar.zapfast.core.designsystem.haptics.ZapHaptic
import com.xenostar.zapfast.core.designsystem.haptics.rememberZapHaptics
import com.xenostar.zapfast.feature.onboarding.LinkKey
import com.xenostar.zapfast.feature.onboarding.MainKey
import com.xenostar.zapfast.feature.onboarding.OnboardingKey
import com.xenostar.zapfast.feature.onboarding.OnboardingScreens
import com.xenostar.zapfast.feature.onboarding.PermissionsKey
import com.xenostar.zapfast.feature.onboarding.SyncKey
import com.xenostar.zapfast.feature.onboarding.WelcomeKey
import com.xenostar.zapfast.feature.onboarding.link.LinkActions
import com.xenostar.zapfast.feature.onboarding.link.LinkScreen
import com.xenostar.zapfast.feature.onboarding.link.LinkStatusLine
import com.xenostar.zapfast.feature.onboarding.link.LinkUiState
import com.xenostar.zapfast.feature.onboarding.link.ShownCode
import com.xenostar.zapfast.feature.onboarding.link.ShownQr
import com.xenostar.zapfast.feature.onboarding.permissions.CardState
import com.xenostar.zapfast.feature.onboarding.permissions.PermissionsScreen
import com.xenostar.zapfast.feature.onboarding.sync.SyncUiState
import com.xenostar.zapfast.feature.onboarding.sync.SyncingScreen
import com.xenostar.zapfast.feature.onboarding.welcome.WelcomeScreen
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

private const val SECOND = 1_000L
private const val ASKING_MILLIS = 1_500L
private const val TYPING_MILLIS = 12_000L
private const val SYNC_MILLIS = 5_000L

/** The real wait with the check before "You're linked" (`LinkViewModel.LINKED_PAUSE_MILLIS`). */
private const val LINKED_MILLIS = 700L
private const val EVENT_WAIT_MILLIS = 300L
private const val CODE_SECONDS = 180
private const val QR_SECONDS = 20
private const val PERCENT = 62
private const val FULL = 100

/** Made up; the design mocks' first. */
private val codes = listOf("K7QX29MD", "ABCD2345", "WXYZ6789")

/**
 * A made-up run from Welcome to the chats (change 027), on the app's own frame and screens. Nothing is stored, nothing
 * connects. What happens on its own in the app happens here for an adb event, as [SampleHostActivity] says; an event
 * for another screen does nothing.
 */
internal class SampleOnboarding(private val haptic: (ZapHaptic) -> Unit) {
    val stack = mutableStateListOf<OnboardingKey>(WelcomeKey)
    var risk by mutableStateOf(false)
    var notifications by mutableStateOf(CardState.Ask)
    var battery by mutableStateOf(CardState.Ask)
    var link by mutableStateOf(newLink())
    var sync by mutableStateOf(SyncUiState())
        private set
    private var asked = 0
    private var shown = 0

    private fun newLink() = LinkUiState(qr = nextQr(), status = LinkStatusLine.Waiting, ready = true)

    private fun nextQr() = ShownQr("made-up-${shown++}", QR_SECONDS)

    fun step(key: OnboardingKey) {
        if (stack.lastOrNull() != key) stack += key
    }

    fun backFrom(key: OnboardingKey) {
        if (stack.lastOrNull() == key && stack.size > 1) stack.removeAt(stack.lastIndex)
    }

    /** By hand the run goes on by itself: a code comes, is typed in on the made-up other phone, and the sync ends. */
    suspend fun askForCode() {
        link = link.copy(pending = true, codeExpired = false, status = LinkStatusLine.Asking)
        delay(ASKING_MILLIS)
        codeArrives()
        val code = link.code?.text
        delay(TYPING_MILLIS)
        if (stack.lastOrNull() != LinkKey || link.code?.text != code) return
        onLink("linked")
        delay(SYNC_MILLIS)
        if (stack.lastOrNull() == SyncKey) synced()
    }

    private fun synced() {
        if (sync.finished) return
        sync = sync.copy(percent = FULL, finished = true)
        haptic(ZapHaptic.Confirm)
    }

    private fun codeArrives() {
        val code = ShownCode(codes[asked++ % codes.size], CODE_SECONDS)
        link = link.copy(code = code, codeExpired = false, pending = false, status = LinkStatusLine.Waiting)
    }

    /** A second passes: both countdowns, and the QR code that is replaced at 0. */
    fun tick() {
        val qr = link.qr ?: return
        val left = (qr.secondsLeft ?: 0) - 1
        link =
            link.copy(
                qr = if (left > 0) qr.copy(secondsLeft = left) else nextQr(),
                code = link.code?.let { it.copy(secondsLeft = (it.secondsLeft - 1).coerceAtLeast(0)) }
            )
    }

    suspend fun on(event: String) {
        // The intent that brings the event pauses the host for a moment (change 026).
        delay(EVENT_WAIT_MILLIS)
        when (stack.lastOrNull()) {
            LinkKey -> onLink(event)

            SyncKey -> if (event == "synced") synced()

            MainKey ->
                if (event == "unlinked") {
                    link = newLink()
                    stack.clear()
                    stack += LinkKey
                }

            else -> Unit
        }
    }

    private suspend fun onLink(event: String) {
        when (event) {
            "code" -> codeArrives()

            "expire" -> link = link.copy(code = null, codeExpired = true)

            "renew" -> {
                link = link.copy(code = null, pending = true, status = LinkStatusLine.Asking)
                delay(SECOND)
                codeArrives()
            }

            "qr" -> link = link.copy(qr = nextQr())

            "linked" -> {
                link = link.copy(status = LinkStatusLine.Linked)
                haptic(ZapHaptic.Confirm)
                delay(LINKED_MILLIS)
                sync = SyncUiState(number = "+1 4155550132")
                stack.clear()
                stack += SyncKey
                delay(SECOND)
                sync = sync.copy(percent = PERCENT)
            }
        }
    }
}

/** A code belongs to the number it was asked for, as in the app. */
private fun LinkUiState.withoutCode() = copy(code = null, codeExpired = false)

/** The run, with [chats] at its end. */
@Composable
internal fun SampleOnboardingPage(events: Flow<String>, onExit: () -> Unit, chats: @Composable () -> Unit) {
    val haptics by rememberUpdatedState(rememberZapHaptics())
    val run = remember { SampleOnboarding { haptics(it) } }
    val scope = rememberCoroutineScope()
    LaunchedEffect(run, events) { events.collect { launch { run.on(it) } } }
    LaunchedEffect(run) {
        while (true) {
            delay(SECOND)
            run.tick()
        }
    }
    OnboardingScreens(
        run.stack,
        onBack = { if (run.stack.size > 1) run.stack.removeAt(run.stack.lastIndex) else onExit() },
        welcome = { WelcomeScreen(run.risk, { run.risk = it }, { run.step(PermissionsKey) }) },
        permissions = {
            PermissionsScreen(
                run.notifications,
                run.battery,
                onBack = { run.backFrom(PermissionsKey) },
                onAllowNotifications = { run.notifications = CardState.Allowed },
                onAllowBattery = { run.battery = CardState.Allowed },
                onNotNow = { run.battery = CardState.Declined },
                onContinue = { run.step(LinkKey) }
            )
        },
        link = {
            LinkScreen(
                run.link,
                LinkActions(
                    onBack = { if (run.stack.size > 1) run.backFrom(LinkKey) else onExit() },
                    onTab = { run.link = run.link.copy(tab = it) },
                    onCountry = { run.link = run.link.copy(country = it).withoutCode() },
                    onOtherCode = { run.link = run.link.copy(otherCode = it).withoutCode() },
                    onNumber = { run.link = run.link.copy(number = it).withoutCode() },
                    onGetCode = { scope.launch { run.askForCode() } },
                    onCopy = { haptics(ZapHaptic.Confirm) }
                )
            )
        },
        syncing = {
            SyncingScreen(run.sync) {
                run.stack.clear()
                run.stack += MainKey
            }
        },
        main = chats
    )
}
