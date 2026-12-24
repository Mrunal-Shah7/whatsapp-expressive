package com.xenostar.zapfast.core.data

import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.MessageReceipts
import com.xenostar.zapfast.core.model.MessageRef
import com.xenostar.zapfast.core.testing.FakeCoreBridge
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import uniffi.zapfast_ffi.FfiCommand

/** AC-23 (spec 022): message info follows one message, and stops when it is left. */
class ReceiptsRepositoryTest {
    private val bridge = FakeCoreBridge()
    private val chat = ChatId("g")

    private fun answer(id: String) = MessageReceipts(MessageRef(chat, id), emptyList())

    @Test
    fun itsReceiptsOnlyUntilItIsLeft() = runTest {
        val repository = DefaultReceiptsRepository(bridge, StandardTestDispatcher(testScheduler))
        val seen = mutableListOf<MessageReceipts?>()
        val job = launch { repository.receipts(MessageRef(chat, "1")).collect { seen += it } }
        runCurrent()
        assertEquals(listOf<FfiCommand>(FfiCommand.WatchReceipts("g", "1")), bridge.sent)
        bridge.receipts.tryEmit(answer("other"))
        bridge.receipts.tryEmit(answer("1"))
        runCurrent()
        assertEquals(listOf(null, answer("1")), seen)
        job.cancel()
        runCurrent()
        assertEquals(FfiCommand.StopWatchingReceipts, bridge.sent.last())
    }

    /** The core follows one message at a time: the screen left last must not stop the next one's. */
    @Test
    fun leavingOneScreenKeepsTheNext() = runTest {
        val repository = DefaultReceiptsRepository(bridge, StandardTestDispatcher(testScheduler))
        val first = launch { repository.receipts(MessageRef(chat, "1")).collect {} }
        runCurrent()
        val second = launch { repository.receipts(MessageRef(chat, "2")).collect {} }
        runCurrent()
        first.cancel()
        runCurrent()
        assertEquals(FfiCommand.WatchReceipts("g", "2"), bridge.sent.last())
        second.cancel()
        runCurrent()
        assertEquals(FfiCommand.StopWatchingReceipts, bridge.sent.last())
    }
}
