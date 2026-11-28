package com.android.purebilibili.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import com.android.purebilibili.core.platform.LocalPlatformContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.core.store.BackToTopSettingsStore
import com.android.purebilibili.core.store.DEFAULT_BACK_TO_TOP_BUTTON_ENABLED

@Composable
fun rememberBackToTopButtonEnabled(): Boolean {
    val context = LocalPlatformContext.current
    val preferenceFlow = remember(context) {
        BackToTopSettingsStore.isEnabled(context)
    }
    val enabled by preferenceFlow.collectAsStateWithLifecycle(
        initialValue = DEFAULT_BACK_TO_TOP_BUTTON_ENABLED,
    )
    return enabled
}
