package com.android.purebilibili.feature.anime4k.gl

import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.appScopeContext

internal actual fun readAnime4KShaderAssetText(context: PlatformContext, fileName: String): String =
    context.appScopeContext().assets.open("anime4k/$fileName")
        .bufferedReader(Charsets.UTF_8)
        .use { it.readText() }
