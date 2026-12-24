package com.xenostar.zapfast.feature.conversation.forward

import com.xenostar.zapfast.core.data.share.PickerRows
import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.CoreState
import com.xenostar.zapfast.core.model.ForwardRequest
import com.xenostar.zapfast.core.model.LinkStatus
import com.xenostar.zapfast.core.model.PickerRow
import com.xenostar.zapfast.core.testing.FakeForwardRepository
import com.xenostar.zapfast.core.testing.FakeLinkRepository
import com.xenostar.zapfast.core.testing.MainDispatcherRule
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** AC-18 (spec 022): the limit, the ticks, the search, and that nothing is sent before Send. */
class ForwardViewModelTest {
    @get:Rule
    val main = MainDispatcherRule()

    private val rows = object : PickerRows {
        override val rows = MutableStateFlow<List<PickerRow>?>(null)
    }
    private val forwards = FakeForwardRepository()
    private val link = FakeLinkRepository().apply { state.value = CoreState.Running(LinkStatus.Connected) }
    private val request = ForwardRequest(ChatId("from"), listOf("1", "2"), labelled = true)
    private val effects = mutableListOf<ForwardEffect>()

    private fun test(block: suspend TestScope.(ForwardViewModel) -> Unit) = runTest(main.dispatcher) {
        val vm = ForwardViewModel(request, rows, forwards, link)
        backgroundScope.launch { vm.effects.collect { effects += it } }
        runCurrent()
        block(vm)
    }

    private fun chat(n: Int) = PickerRow(ChatId("$n"), "Chat $n")

    private fun TestScope.tick(vm: ForwardViewModel, vararg ids: Int) {
        ids.forEach { vm.onToggle(ChatId("$it")) }
        runCurrent()
    }

    @Test
    fun nothingIsChosenBeforeTheLimitIsKnown() {
        forwards.answer = CompletableDeferred()
        test { vm ->
            assertNull("not loaded yet", vm.state.value.picker.rows)
            rows.rows.value = List(7, ::chat)
            tick(vm, 1)
            assertTrue(vm.state.value.chosen.isEmpty())
            forwards.answer.complete(5)
            runCurrent()
            tick(vm, 1)
            assertEquals(listOf(chat(1)), vm.state.value.chosen)
            assertTrue(effects.isEmpty())
        }
    }

    @Test
    fun theSixthTickIsRefused() = test { vm ->
        rows.rows.value = List(7, ::chat)
        runCurrent()
        tick(vm, 0, 1, 2, 3, 4, 5)
        assertEquals(5, vm.state.value.chosen.size)
        assertEquals(listOf<ForwardEffect>(ForwardEffect.OverLimit(5)), effects)
    }

    @Test
    fun oneChatForAMessageForwardedManyTimes() {
        forwards.answer = CompletableDeferred(1)
        test { vm ->
            rows.rows.value = List(3, ::chat)
            runCurrent()
            tick(vm, 0, 1)
            assertEquals(listOf(chat(0)), vm.state.value.chosen)
            assertEquals(listOf<ForwardEffect>(ForwardEffect.OverLimit(1)), effects)
        }
    }

    @Test
    fun theSearchKeepsTheTicks() = test { vm ->
        rows.rows.value = List(7, ::chat)
        runCurrent()
        tick(vm, 1)
        vm.onSearching(true)
        vm.onSearch("chat 6")
        runCurrent()
        assertEquals(listOf(chat(6)), vm.state.value.picker.visible())
        assertEquals(listOf(chat(1)), vm.state.value.chosen)
        vm.onSearching(false)
        runCurrent()
        assertEquals(7, vm.state.value.picker.visible().size)
    }

    @Test
    fun sendGoesToTheChosenOnce() = test { vm ->
        rows.rows.value = List(7, ::chat)
        runCurrent()
        vm.onSend()
        assertTrue("nobody chosen", forwards.calls.isEmpty())
        tick(vm, 3, 1)
        // The screen takes taps until it is gone: the second sends nothing.
        vm.onSend()
        vm.onSend()
        runCurrent()
        val to = listOf(ChatId("3"), ChatId("1"))
        assertEquals(listOf(FakeForwardRepository.Call(ChatId("from"), listOf("1", "2"), to)), forwards.calls)
        assertEquals(listOf<ForwardEffect>(ForwardEffect.Sent), effects)
    }

    @Test
    fun nothingIsSentOffline() = test { vm ->
        rows.rows.value = List(2, ::chat)
        link.state.value = CoreState.Running(LinkStatus.Connecting)
        runCurrent()
        tick(vm, 1)
        vm.onSend()
        runCurrent()
        assertTrue(forwards.calls.isEmpty())
        assertEquals(listOf<ForwardEffect>(ForwardEffect.Offline), effects)
        assertEquals(listOf(chat(1)), vm.state.value.chosen)
    }
}
