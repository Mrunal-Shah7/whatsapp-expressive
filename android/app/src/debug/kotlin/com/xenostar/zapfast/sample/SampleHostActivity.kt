package com.xenostar.zapfast.sample

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme
import kotlinx.coroutines.flow.MutableSharedFlow

/** What the host was asked to show; [start] makes each request a fresh page. */
private data class Request(val page: String, val start: Int)

/**
 * The sample host (change 023): real screens on made-up data, for recording its motions. Debug builds
 * only, opened by adb only (its permission is the shell's), in a process of its own, so it never meets the app's
 * connection, archive or chats. It has no Hilt injection and starts nothing.
 *
 * `adb shell am start -n com.xenostar.zapfast/.sample.SampleHostActivity --es page chats`
 *
 * With `--es do message` instead of a page, something happens on the open one (change 025; [SampleConversation]
 * and, for the chat list, [SampleChatList]) or on the way to it (change 027; [SampleOnboarding]).
 */
class SampleHostActivity : ComponentActivity() {
    private var request by mutableStateOf(Request(PAGE_CHATS, start = 0))
    private val files by lazy { SampleFiles(this) }
    private val events = MutableSharedFlow<String>(extraBufferCapacity = 8)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        hideStatusBar()
        read(intent)
        setContent {
            ZapTheme {
                key(request) { SamplePage(request.page, files, events, onExit = ::finish) }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        read(intent)
    }

    private fun read(intent: Intent) {
        val event = intent.getStringExtra("do")
        if (event != null) {
            events.tryEmit(event)
            return
        }
        request =
            Request(
                intent.getStringExtra("page") ?: PAGE_CHATS,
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
