package com.android.purebilibili.feature.settings

import androidx.compose.runtime.Composable
import com.android.purebilibili.core.platform.PlatformContext

internal expect fun canWriteSystemSettings(context: PlatformContext): Boolean

@Composable
internal expect fun rememberWriteSystemSettingsRequester(
    onResult: () -> Unit,
): () -> Boolean
