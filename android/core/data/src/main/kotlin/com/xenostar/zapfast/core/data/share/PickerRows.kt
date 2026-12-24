package com.xenostar.zapfast.core.data.share

import com.xenostar.zapfast.core.bridge.ApplicationScope
import com.xenostar.zapfast.core.data.ChatRepository
import com.xenostar.zapfast.core.data.ComposerRepository
import com.xenostar.zapfast.core.data.writable
import com.xenostar.zapfast.core.model.ChatKind
import com.xenostar.zapfast.core.model.PickerRow
import com.xenostar.zapfast.core.model.Writable
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn

/** The chats something can be sent to (plan 030, built by change 022): the chat list's writable ones, in its order. */
interface PickerRows {
    /** Null until the chat list is known. */
    val rows: StateFlow<List<PickerRow>?>
}

@Singleton
class DefaultPickerRows
@Inject
constructor(
    chats: ChatRepository,
    composer: ComposerRepository,
    @ApplicationScope scope: CoroutineScope
) : PickerRows {
    override val rows: StateFlow<List<PickerRow>?> =
        combine(chats.chats, composer.blocked) { list, blocked ->
            list?.filter { writable(it, blocked) == Writable.Yes }
                ?.map { PickerRow(it.id, it.name, it.members.size.takeIf { _ -> it.kind == ChatKind.Group }) }
        }.flowOn(Dispatchers.Default).stateIn(scope, SharingStarted.WhileSubscribed(), null)
}
