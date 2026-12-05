package com.android.purebilibili.feature.settings

import com.android.purebilibili.core.platform.PlatformContext

internal expect fun persistImageSaveTreePermission(
    context: PlatformContext,
    treeUriOrPath: String,
)

internal expect fun updatePlatformDiagnosticsEnabled(
    context: PlatformContext,
    enabled: Boolean,
)

internal expect fun openAppOpenByDefaultSettings(context: PlatformContext): Boolean
