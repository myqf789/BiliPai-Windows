package com.android.purebilibili.core.theme

import androidx.compose.ui.text.font.FontFamily
import com.android.purebilibili.core.platform.PlatformContext

expect fun cachedStoredAppFontFamily(fileName: String): FontFamily?

expect fun loadStoredAppFontFamily(context: PlatformContext, fileName: String): FontFamily?
