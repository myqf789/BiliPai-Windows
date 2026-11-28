package com.android.purebilibili.core.platform

import android.content.Context
import java.util.concurrent.atomic.AtomicReference

actual typealias PlatformContext = Context

actual fun PlatformContext.appScopeContext(): PlatformContext = applicationContext ?: this

actual object AppRuntimeContext {
    private val ref = AtomicReference<Context?>(null)

    actual fun set(context: PlatformContext) {
        ref.set(context.applicationContext ?: context)
    }

    actual fun getOrNull(): PlatformContext? = ref.get()

    actual fun require(): PlatformContext =
        checkNotNull(ref.get()) { "AppRuntimeContext has not been initialized on Android" }
}
