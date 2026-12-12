package com.xenostar.zapfast

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.lifecycleScope
import com.xenostar.zapfast.core.data.AcknowledgmentStore
import com.xenostar.zapfast.core.data.LinkedStore
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme
import com.xenostar.zapfast.feature.onboarding.OnboardingHost
import com.xenostar.zapfast.service.ConnectionServiceStarter
import com.xenostar.zapfast.shell.MainShell
import com.xenostar.zapfast.shell.ShowOnline
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.launch

/**
 * The single activity (PRD D-25): onboarding (change 007), then the main shell with the chat list (change 015), on
 * ZapTheme (change 005), with the defaults (System, AMOLED off) until Settings › Appearance exists (item 28).
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var acknowledgment: AcknowledgmentStore

    @Inject lateinit var linked: LinkedStore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ZapTheme {
                OnboardingHost(onExit = ::finish, main = {
                    ShowOnline()
                    MainShell()
                })
            }
        }
    }

    override fun onStart() {
        super.onStart()
        // The connection service owns the core (change 006); nothing reaches WhatsApp before the risk is acknowledged
        // (change 007), except on an install that is already linked.
        lifecycleScope.launch {
            if (shouldStartService(acknowledgment.isAcknowledged(), linked.isLinked())) {
                ConnectionServiceStarter.start(this@MainActivity, ConnectionServiceStarter.ACTION_SCREEN)
            }
        }
    }
}
