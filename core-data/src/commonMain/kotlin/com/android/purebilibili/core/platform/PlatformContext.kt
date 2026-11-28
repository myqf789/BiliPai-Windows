package com.android.purebilibili.core.platform

/**
 * Opaque platform context handle:
 * - Android: `android.content.Context`
 * - Desktop: portable runtime context carrying [PortableStorageConfig]
 */
expect abstract class PlatformContext

expect fun PlatformContext.appScopeContext(): PlatformContext

expect object AppRuntimeContext {
    fun set(context: PlatformContext)
    fun getOrNull(): PlatformContext?
    fun require(): PlatformContext
}
