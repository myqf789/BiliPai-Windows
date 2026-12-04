package com.android.purebilibili.feature.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.android.purebilibili.core.platform.LocalPlatformContext
import com.android.purebilibili.core.platform.PlatformContext

internal expect object FeatureBinaryDrawables {
    fun resolveCoilModel(context: PlatformContext, name: String): Any?
}

@Composable
internal fun rememberFeatureBinaryDrawableModel(name: String): Any? {
    val context = LocalPlatformContext.current
    return remember(context, name) { FeatureBinaryDrawables.resolveCoilModel(context, name) }
}
