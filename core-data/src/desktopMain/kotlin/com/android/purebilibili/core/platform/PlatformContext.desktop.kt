package com.android.purebilibili.core.platform

import java.util.concurrent.atomic.AtomicReference

actual class PlatformContext(
    private val customConfig: PortableStorageConfig? = null,
) {
    val storageConfig: PortableStorageConfig
        get() = customConfig ?: AppPaths.resolve()

    companion object {
        val Default: PlatformContext = PlatformContext()
    }
}

actual fun PlatformContext.appScopeContext(): PlatformContext = this

actual object AppRuntimeContext {
    private val ref = AtomicReference<PlatformContext?>(null)

    actual fun set(context: PlatformContext) {
        ref.set(context)
    }

    actual fun getOrNull(): PlatformContext? = ref.get() ?: PlatformContext.Default

    actual fun require(): PlatformContext = ref.get() ?: PlatformContext.Default
}
