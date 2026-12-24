package com.xenostar.zapfast.core.testing

import com.xenostar.zapfast.core.data.TextClipboard

/** A clipboard that remembers (change 022); [showsNotice] as on Android 13 and later. */
class FakeTextClipboard(var showsNotice: Boolean = true) : TextClipboard {
    val copied = mutableListOf<String>()

    override fun copy(text: String): Boolean {
        copied += text
        return showsNotice
    }
}
