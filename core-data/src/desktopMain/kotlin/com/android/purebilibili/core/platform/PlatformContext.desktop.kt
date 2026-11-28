package com.android.purebilibili.core.platform

import java.util.concurrent.atomic.AtomicReference

actual abstract class PlatformContext {
    abstract val storageConfig: PortableStorageConfig

    private class DesktopPlatformContext(
        customConfig: PortableStorageConfig?,
    ) : PlatformContext() {
        override val storageConfig: PortableStorageConfig = customConfig ?: AppPaths.resolve()
    }

    companion object {
        val Default: PlatformContext = DesktopPlatformContext(null)

        operator fun invoke(customConfig: PortableStorageConfig? = null): PlatformContext =
            DesktopPlatformContext(customConfig)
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
