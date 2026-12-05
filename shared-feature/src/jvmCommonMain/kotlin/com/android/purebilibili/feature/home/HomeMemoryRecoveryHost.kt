package com.android.purebilibili.feature.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.android.purebilibili.core.store.TokenManager

@Composable
fun rememberHomeMemoryRecoveryReady(viewModel: HomeViewModel): Boolean {
    val host = currentHomeRecoveryHost()
    val ownsHome = remember(host) { HomeMemoryRecoveryHooks.isHomeHost(host) }
    var ready by remember(viewModel, ownsHome) {
        mutableStateOf(!ownsHome || HomeMemoryRecoveryRuntime.pending.value == null)
    }
    LaunchedEffect(viewModel, ownsHome) {
        HomeMemoryRecoveryRuntime.pending.collect { transfer ->
            if (ownsHome && transfer != null) {
                val snapshot = HomeMemoryRecoveryRuntime.take(TokenManager.midCache ?: 0L)
                if (snapshot != null) {
                    ready = false
                    viewModel.restoreMemorySnapshot(snapshot)
                }
            }
            ready = true
        }
    }
    return ready
}
