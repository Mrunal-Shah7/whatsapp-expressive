package com.xenostar.zapfast.feature.onboarding.link

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.xenostar.zapfast.core.data.LinkRepository
import com.xenostar.zapfast.core.model.CoreState
import com.xenostar.zapfast.core.model.LinkStatus
import com.xenostar.zapfast.core.model.PairingCode
import com.xenostar.zapfast.feature.onboarding.MainKey
import com.xenostar.zapfast.feature.onboarding.Navigate
import com.xenostar.zapfast.feature.onboarding.SyncKey
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Link (spec 007, F-ONB-4 to F-ONB-6): the pairing session the core shows, the owner's code requests with their
 * renewal (plan 007's table), the live status, and the move to Syncing (or the chat list, when already linked on
 * arrival). Countdowns are counted in whole seconds by a ticker that runs only while a code or a QR shows.
 */
// One handler per input (core state, network, errors, the owner's controls, the ticker) on one shared state;
// splitting them across classes would only pass that state around.
@Suppress("TooManyFunctions")
@HiltViewModel
class LinkViewModel
@Inject
constructor(private val repository: LinkRepository, private val entered: EnteredCountry) :
    ViewModel() {
    private val mutableState = MutableStateFlow(LinkUiState())
    val state: StateFlow<LinkUiState> = mutableState.asStateFlow()

    private val moves = Channel<Navigate>(Channel.BUFFERED)
    val effects: Flow<Navigate> = moves.receiveAsFlow()

    private val links = Channel<Unit>(Channel.BUFFERED)

    /** Linking succeeded on this screen. Handed over once, so a recreated screen does not play its haptic again. */
    val linkedOnce: Flow<Unit> = links.receiveAsFlow()

    private val renewal = CodeRenewal()
    private var core: CoreState = CoreState.Stopped
    private var usable = true
    private var seenOtherState = false
    private var linked = false
    private var lastDigits: String? = null

    /** A code the screen no longer shows (expired, or for a number since changed) and never shows again. */
    private var dismissedCode: String? = null
    private var countdownDone = false
    private var refreshHandled = false
    private var codeElapsed = 0
    private var codeLifetime = DEFAULT_CODE_SECONDS
    private var qrElapsed = 0
    private var qrLifetime: Int? = null
    private var ticker: Job? = null

    init {
        viewModelScope.launch { repository.state.collect(::onCore) }
        viewModelScope.launch {
            repository.usableNetwork.collect {
                usable = it
                publish()
            }
        }
        viewModelScope.launch { repository.errors.collect(::onError) }
    }

    fun onTab(tab: LinkTab) = mutableState.update { it.copy(tab = tab) }

    fun onCountry(country: Country) {
        if (country == mutableState.value.country) return
        numberChanged()
        mutableState.update { it.copy(country = country, error = null) }
    }

    fun onOtherCode(input: String) {
        numberChanged()
        mutableState.update { it.copy(otherCode = otherCode(input), error = null) }
    }

    fun onNumber(input: String) {
        val digits = phoneDigits(input)
        if (digits == mutableState.value.number) return
        numberChanged()
        mutableState.update { it.copy(number = digits, error = null) }
    }

    /**
     * A shown code belongs to the number it was asked for: once the number changes it goes, "Get code" comes back for
     * the new one, and nothing is renewed for the old one.
     */
    private fun numberChanged() {
        renewal.numberChanged()
        lastDigits = null
        mutableState.value.code?.let { dismissedCode = it.text }
        mutableState.update { it.copy(code = null, codeExpired = false) }
        publish()
    }

    /** "Get code" and "Get a new code": the owner's own request. */
    fun onGetCode() {
        val current = mutableState.value
        if (!current.canGetCode) return
        renewal.ownRequest()
        lastDigits = fullNumber(current.countryCode, current.number)
        entered.code = current.countryCode
        send()
    }

    private fun ready(): Boolean = requestOffered(core) && !mutableState.value.pending

    private fun send() {
        val digits = lastDigits ?: return
        repository.requestPairingCode(digits)
        mutableState.update { it.copy(pending = true, error = null, codeExpired = false) }
        publish()
    }

    private fun onCore(state: CoreState) {
        val wasReady = ready()
        core = state
        val link = (state as? CoreState.Running)?.link
        if (link == LinkStatus.Connected) {
            onConnected()
            return
        }
        seenOtherState = true
        val unlinked = link as? LinkStatus.Unlinked
        updateCode(unlinked)
        updateQr(unlinked)
        if (!requestOffered(state)) mutableState.update { it.copy(pending = false) }
        if (!wasReady && ready() && renewal.becameReady()) send()
        publish()
    }

    private fun updateCode(unlinked: LinkStatus.Unlinked?) {
        val incoming = unlinked?.code
        val shown = mutableState.value.code
        val refresh = unlinked?.refresh
        when {
            incoming != null -> onIncomingCode(incoming, shown)

            refresh != null && !refreshHandled -> {
                refreshHandled = true
                mutableState.update { it.copy(code = null) }
                if (renewal.refresh(refresh, ready())) send()
                mutableState.update { it.copy(codeExpired = renewal.expired) }
            }

            shown != null && refresh == null && !mutableState.value.pending -> {
                renewal.codeDropped()
                mutableState.update { it.copy(code = null, codeExpired = false) }
            }

            shown != null -> mutableState.update { it.copy(code = null) }
        }
        if (refresh == null) refreshHandled = false
    }

    /**
     * Whether [code] may show: never one dismissed before, and never one asked for before this screen (Back, then
     * Continue) or for a number changed since. Such a code answers the request that was on its way, so the next one can
     * be sent (TR-069).
     */
    private fun accepts(code: String): Boolean = when {
        code == dismissedCode -> false

        lastDigits == null -> {
            dismissedCode = code
            mutableState.update { it.copy(pending = false) }
            false
        }

        else -> true
    }

    /** A new code starts its countdown; the same code with a new lifetime only re-times it. */
    private fun onIncomingCode(incoming: PairingCode, shown: ShownCode?) {
        if (!accepts(incoming.code)) return
        if (incoming.code != shown?.text) {
            countdownDone = false
            codeElapsed = 0
            codeLifetime = incoming.lifetime?.inWholeSeconds?.toInt() ?: DEFAULT_CODE_SECONDS
            renewal.codeShown()
            mutableState.update {
                it.copy(
                    code = ShownCode(incoming.code, codeLifetime),
                    codeExpired = false,
                    pending = false,
                    error = null
                )
            }
            return
        }
        val lifetime = incoming.lifetime?.inWholeSeconds?.toInt()
        if (lifetime != null && lifetime != codeLifetime) {
            codeLifetime = lifetime
            mutableState.update { it.copy(code = shown.copy(secondsLeft = (lifetime - codeElapsed).coerceAtLeast(0))) }
        }
    }

    private fun updateQr(unlinked: LinkStatus.Unlinked?) {
        val incoming = unlinked?.qr
        val shown = mutableState.value.qr
        when {
            incoming == null -> mutableState.update { it.copy(qr = null) }

            incoming.payload != shown?.payload -> {
                qrElapsed = 0
                qrLifetime = incoming.lifetime?.inWholeSeconds?.toInt()
                mutableState.update { it.copy(qr = ShownQr(incoming.payload, qrLifetime)) }
            }

            else -> {
                val lifetime = incoming.lifetime?.inWholeSeconds?.toInt()
                if (lifetime != null && lifetime != qrLifetime) {
                    qrLifetime = lifetime
                    mutableState.update {
                        it.copy(qr = shown.copy(secondsLeft = (lifetime - qrElapsed).coerceAtLeast(0)))
                    }
                }
            }
        }
    }

    private fun onError(message: String) {
        if (!mutableState.value.pending) return
        mutableState.update { it.copy(pending = false, error = message.removePrefix(REQUEST_FAILURE_PREFIX)) }
        // A failed request is never retried by itself (spec 007), so a renewal that waited for it is dropped too.
        renewal.cancelDue()
        publish()
    }

    private fun onConnected() {
        if (linked) return
        linked = true
        stopTicker()
        val home = !seenOtherState
        mutableState.update { it.copy(status = LinkStatusLine.Linked, pending = false) }
        if (!home) links.trySend(Unit)
        viewModelScope.launch {
            if (!home) delay(LINKED_PAUSE_MILLIS)
            moves.send(Navigate(if (home) MainKey else SyncKey, replace = true))
        }
    }

    private fun tick() {
        val current = mutableState.value
        current.code?.let { code ->
            codeElapsed++
            val left = codeLifetime - codeElapsed
            mutableState.update { it.copy(code = code.copy(secondsLeft = left.coerceAtLeast(0))) }
            if (left <= 0 && !countdownDone) {
                countdownDone = true
                if (renewal.countdownEnded(ready())) send()
                if (renewal.expired) {
                    dismissedCode = code.text
                    mutableState.update { it.copy(code = null, codeExpired = true) }
                }
            }
        }
        current.qr?.let { qr ->
            qrElapsed++
            val lifetime = qrLifetime ?: return@let
            mutableState.update { it.copy(qr = qr.copy(secondsLeft = (lifetime - qrElapsed).coerceAtLeast(0))) }
        }
        publish()
    }

    private fun publish() {
        if (linked) return
        mutableState.update {
            it.copy(
                status = linkStatusLine(core, usable, it.pending),
                failure = failureReason(core),
                ready = requestOffered(core)
            )
        }
        val counting = mutableState.value.code != null || mutableState.value.qr != null
        if (counting && ticker == null) {
            ticker =
                viewModelScope.launch {
                    while (isActive) {
                        delay(TICK_MILLIS)
                        tick()
                    }
                }
        } else if (!counting) {
            stopTicker()
        }
    }

    private fun stopTicker() {
        ticker?.cancel()
        ticker = null
    }

    companion object {
        /** A code without a lifetime counts down from WhatsApp's usual 3 minutes. */
        const val DEFAULT_CODE_SECONDS = 180

        /** Time for the check-morph before Syncing opens (spec 007: about 600 ms). */
        const val LINKED_PAUSE_MILLIS = 700L

        private const val TICK_MILLIS = 1_000L
        private const val REQUEST_FAILURE_PREFIX = "Could not link by phone number: "
    }
}
