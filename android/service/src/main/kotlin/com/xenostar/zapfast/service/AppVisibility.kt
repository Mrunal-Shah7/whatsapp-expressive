package com.xenostar.zapfast.service

import kotlinx.coroutines.flow.StateFlow

/** Whether one of ZapFast's screens is in the foreground. */
interface AppVisibility {
    val visible: StateFlow<Boolean>
}
