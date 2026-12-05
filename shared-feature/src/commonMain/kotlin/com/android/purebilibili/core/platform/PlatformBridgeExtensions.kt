package com.android.purebilibili.core.platform

/**
 * Compatibility alias for callers migrating from Android `context.appContext` to KMP [appScopeContext].
 */
val PlatformContext.appContext: PlatformContext
    get() = appScopeContext()

/**
 * Bridges BiliPai's [PlatformContext] to Coil 3's [coil3.PlatformContext].
 */
expect fun PlatformContext.asCoilPlatformContext(): coil3.PlatformContext
