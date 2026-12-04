package com.android.purebilibili.feature.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import com.android.purebilibili.core.platform.AppRuntimeContext
import com.android.purebilibili.core.platform.LocalPlatformContext
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.PlatformStringResolver

/**
 * Multiplatform string lookup backed by [PlatformStringResolver] and [FeatureStringTable].
 */
fun featureString(
    key: String,
    vararg args: Any,
    context: PlatformContext = AppRuntimeContext.require(),
): String {
    val fallback = FeatureStringTable.entries[key] ?: key
    return PlatformStringResolver.resolve(context, key, fallback, *args)
}

@Composable
@ReadOnlyComposable
fun rememberFeatureString(key: String): String {
    val fallback = FeatureStringTable.entries[key] ?: key
    return PlatformStringResolver.resolve(LocalPlatformContext.current, key, fallback)
}

@Composable
fun rememberFeatureString(key: String, vararg args: Any): String {
    val fallback = FeatureStringTable.entries[key] ?: key
    return PlatformStringResolver.resolve(LocalPlatformContext.current, key, fallback, *args)
}
