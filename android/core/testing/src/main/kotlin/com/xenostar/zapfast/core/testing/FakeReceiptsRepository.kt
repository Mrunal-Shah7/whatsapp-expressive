package com.xenostar.zapfast.core.testing

import com.xenostar.zapfast.core.data.ReceiptsRepository
import com.xenostar.zapfast.core.model.MessageReceipts
import com.xenostar.zapfast.core.model.MessageRef
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** Scripted receipts for JVM tests (change 022). */
class FakeReceiptsRepository : ReceiptsRepository {
    val asked = mutableListOf<MessageRef>()
    val receipts = MutableStateFlow<MessageReceipts?>(null)

    override fun receipts(ref: MessageRef): Flow<MessageReceipts?> {
        asked += ref
        return receipts
    }
}
