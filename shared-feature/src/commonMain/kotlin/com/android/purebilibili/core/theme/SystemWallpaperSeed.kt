package com.android.purebilibili.core.theme

import androidx.compose.ui.graphics.Color
import com.android.purebilibili.core.platform.PlatformContext

expect fun readSystemWallpaperSeed(context: PlatformContext): Color?
