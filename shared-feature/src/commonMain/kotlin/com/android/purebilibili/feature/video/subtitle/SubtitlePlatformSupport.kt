package com.android.purebilibili.feature.video.subtitle

import androidx.compose.ui.text.font.FontFamily
import com.android.purebilibili.core.platform.PlatformContext

internal expect fun postSubtitleSessionIdle(action: () -> Unit)

expect fun loadSubtitleFontFamily(context: PlatformContext, fileName: String): FontFamily?
