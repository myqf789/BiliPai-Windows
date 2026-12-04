package com.android.purebilibili.feature.video.danmaku

import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.danmaku.engine.PlatformTypeface

internal expect fun resolveDanmakuTypeface(fontWeight: Int): PlatformTypeface

internal expect fun resolveStatusBarHeightPx(context: PlatformContext): Int
