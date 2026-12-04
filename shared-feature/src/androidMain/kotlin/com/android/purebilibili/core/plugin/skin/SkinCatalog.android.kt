package com.android.purebilibili.core.plugin.skin

import com.android.purebilibili.core.platform.PlatformContext

actual object SkinCatalogAssetLoader {
    actual fun readCatalogJson(context: PlatformContext, fileName: String): String =
        context.assets.open(fileName).use { stream ->
            stream.readBytes().decodeToString()
        }
}
