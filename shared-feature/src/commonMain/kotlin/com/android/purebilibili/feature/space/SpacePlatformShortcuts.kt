package com.android.purebilibili.feature.space

import com.android.purebilibili.core.platform.PlatformContext

internal expect fun canPinSpaceShortcuts(context: PlatformContext): Boolean

internal expect fun pinSpaceShortcut(context: PlatformContext, mid: Long, name: String): Boolean
