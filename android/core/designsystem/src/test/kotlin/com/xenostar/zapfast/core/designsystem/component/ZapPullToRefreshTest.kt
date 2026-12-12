package com.xenostar.zapfast.core.designsystem.component

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.testing.Variant
import com.xenostar.zapfast.core.testing.captureZap
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The pull-to-refresh indicator while refreshing (change 015, plan step 4). */
@RunWith(AndroidJUnit4::class)
class ZapPullToRefreshTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun refreshing() =
        compose.captureZap("PullToRefreshRefreshing", setOf(Variant.Dark, Variant.Light), heightDp = 200) {
            ZapPullToRefreshBox(refreshing = true, onRefresh = {}, modifier = Modifier.fillMaxSize()) {
                LazyColumn(Modifier.fillMaxSize()) { item { Text("Maya Rodriguez") } }
            }
        }
}
