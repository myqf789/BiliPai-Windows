package com.android.purebilibili.feature.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberUpdatedState
import com.android.purebilibili.core.platform.PlatformContext

internal actual fun canWriteSystemSettings(context: PlatformContext): Boolean = true

@Composable
internal actual fun rememberWriteSystemSettingsRequester(
    onResult: () -> Unit,
): () -> Boolean {
    val currentOnResult = rememberUpdatedState(onResult)
    return {
        currentOnResult.value()
        true
    }
}
