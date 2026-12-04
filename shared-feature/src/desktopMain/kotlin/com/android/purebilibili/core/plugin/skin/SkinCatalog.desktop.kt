package com.android.purebilibili.core.plugin.skin

import com.android.purebilibili.core.platform.PlatformContext

actual object SkinCatalogAssetLoader {
    actual fun readCatalogJson(context: PlatformContext, fileName: String): String {
        val loader = SkinCatalogAssetLoader::class.java.classLoader
        val stream = loader?.getResourceAsStream(fileName)
            ?: throw IllegalStateException("找不到内置装扮索引资源: $fileName")
        return stream.use { it.readBytes().decodeToString() }
    }
}
