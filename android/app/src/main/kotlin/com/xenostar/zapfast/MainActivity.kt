package com.xenostar.zapfast

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.MaterialTheme
import com.xenostar.zapfast.link.LinkRoute
import com.xenostar.zapfast.service.ConnectionServiceStarter
import dagger.hilt.android.AndroidEntryPoint

/**
 * The single activity (PRD D-25). For now it shows the core's link status (change 004). ZapTheme replaces
 * MaterialTheme in build-order item 4; the onboarding screens replace this one in item 6.
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme {
                LinkRoute()
            }
        }
    }

    override fun onStart() {
        super.onStart()
        // The connection service owns the core; opening the screen starts it (TRD §6.3, change 006).
        ConnectionServiceStarter.start(this, ConnectionServiceStarter.ACTION_SCREEN)
    }
}
