package com.xenostar.zapfast.core.data

import com.xenostar.zapfast.core.bridge.CoreBridge
import com.xenostar.zapfast.core.model.MessageReceipts
import com.xenostar.zapfast.core.model.MessageRef
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.onSubscription
import uniffi.zapfast_ffi.FfiCommand

/** Who got, read and played an own group message (change 022, plan "Message info"). */
interface ReceiptsRepository {
    /** The message's receipts, null until the core answers, then each time they change while this is collected. */
    fun receipts(ref: MessageRef): Flow<MessageReceipts?>
}

@Singleton
class DefaultReceiptsRepository
@Inject
constructor(
    private val bridge: CoreBridge,
    @param:ConversationDispatcher private val dispatcher: CoroutineDispatcher
) : ReceiptsRepository {
    /**
     * Whose message the core follows: it follows one at a time, so whoever leaves stops it only while it is still
     * theirs. Touched only on [dispatcher].
     */
    private var watcher: Any? = null

    override fun receipts(ref: MessageRef): Flow<MessageReceipts?> = flow {
        val me = Any()
        emit(null)
        try {
            bridge.receipts
                // Asked only once this listens: the answer comes at once and is not repeated.
                .onSubscription {
                    watcher = me
                    bridge.send(FfiCommand.WatchReceipts(ref.chat.value, ref.id))
                }
                .filter { it.ref == ref }
                .collect { emit(it) }
        } finally {
            if (watcher === me) {
                watcher = null
                bridge.send(FfiCommand.StopWatchingReceipts)
            }
        }
    }.flowOn(dispatcher)
}
