package com.xenostar.zapfast.sample

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme
import com.xenostar.zapfast.core.designsystem.type.LocalZapSmoothTitle

/** What the host was asked to show; [start] makes each request a fresh page. */
private data class Request(val page: String, val smoothTitle: Boolean, val start: Int)

/**
 * The sample host (change 023): real screens on made-up data, for recordings and the title measurement. Debug builds
 * only, opened by adb only (its permission is the shell's), in a process of its own, so it never meets the app's
 * connection, archive or chats. It has no Hilt injection and starts nothing.
 *
 * `adb shell am start -n com.xenostar.zapfast/.sample.SampleHostActivity --es page chats --es title smooth`
 */
class SampleHostActivity : ComponentActivity() {
    private var request by mutableStateOf(Request(PAGE_CHATS, smoothTitle = true, start = 0))
    private val files by lazy { SampleFiles(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        hideStatusBar()
        read(intent)
        setContent {
            ZapTheme {
                CompositionLocalProvider(LocalZapSmoothTitle provides request.smoothTitle) {
                    key(request) { SamplePage(request.page, files, onExit = ::finish) }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        read(intent)
    }

    private fun read(intent: Intent) {
        request =
            Request(
                intent.getStringExtra("page") ?: PAGE_CHATS,
                smoothTitle = intent.getStringExtra("title") != "switch",
                start = request.start + 1
            )
    }

    /** No notification icon may show in a recording. */
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideStatusBar()
    }

    private fun hideStatusBar() {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.statusBars())
    }

    override fun onDestroy() {
        super.onDestroy()
        if (isFinishing) files.delete()
    }
}
