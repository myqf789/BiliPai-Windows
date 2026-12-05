package com.android.purebilibili.core.util

import coil3.request.ImageRequest
import com.android.purebilibili.core.platform.AppRuntimeContext
import com.android.purebilibili.core.platform.PlatformContext
import java.io.File
import java.net.URI

internal actual fun ImageRequest.Builder.disableRgb565Compat(): ImageRequest.Builder = this

internal actual fun ImageRequest.biliAppPlatformContext(): PlatformContext =
    AppRuntimeContext.require()

internal actual fun resolveImageRequestDataUrl(data: Any?): String? = when (data) {
    is String -> data
    is URI -> data.toString()
    is File -> data.toURI().toString()
    else -> null
}
