package com.android.purebilibili.feature.common

import com.android.purebilibili.core.platform.PlatformContext

internal actual object FeatureBinaryDrawables {
    actual fun resolveCoilModel(context: PlatformContext, name: String): Any? {
        val resType = if (name == "ic_launcher_3d") "mipmap" else "drawable"
        val resId = context.resources.getIdentifier(name, resType, context.packageName)
        return resId.takeIf { it != 0 }
    }
}
