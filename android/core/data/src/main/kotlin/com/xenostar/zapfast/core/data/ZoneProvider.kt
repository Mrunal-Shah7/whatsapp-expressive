package com.xenostar.zapfast.core.data

import java.time.ZoneId
import javax.inject.Qualifier

/** The phone's time zone, read each time, so a change of zone shows at the next tick (spec 015, "Time"). */
fun interface ZoneProvider {
    fun zone(): ZoneId
}

/** The one-thread dispatcher the typing state lives on (plan 015), a test dispatcher in tests. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class TypingDispatcher
