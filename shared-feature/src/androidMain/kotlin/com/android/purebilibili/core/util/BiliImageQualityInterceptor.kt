@file:JvmName("BiliImageQualityInterceptorAndroidKt")

package com.android.purebilibili.core.util

import android.net.Uri
import coil3.request.ImageRequest
import coil3.request.allowRgb565
import com.android.purebilibili.core.platform.PlatformContext

internal actual fun ImageRequest.Builder.disableRgb565Compat(): ImageRequest.Builder =
    allowRgb565(false)

internal actual fun ImageRequest.biliAppPlatformContext(): PlatformContext = context

internal actual fun resolveImageRequestDataUrl(data: Any?): String? = when (data) {
    is String -> data
    is Uri -> data.toString()
    else -> null
}
