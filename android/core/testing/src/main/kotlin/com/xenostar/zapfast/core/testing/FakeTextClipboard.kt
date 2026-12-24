package com.xenostar.zapfast.core.testing

import com.xenostar.zapfast.core.data.CopyResult
import com.xenostar.zapfast.core.data.TextClipboard

/** A clipboard that remembers (change 022) and answers [result]. */
class FakeTextClipboard(var result: CopyResult = CopyResult.Noticed) : TextClipboard {
    val copied = mutableListOf<String>()

    override fun copy(text: String): CopyResult {
        if (result != CopyResult.TooLong) copied += text
        return result
    }
}
