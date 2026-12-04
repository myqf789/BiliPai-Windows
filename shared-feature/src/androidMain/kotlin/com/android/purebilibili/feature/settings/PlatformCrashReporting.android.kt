package com.android.purebilibili.feature.settings

actual fun setPlatformCrashReportingEnabled(enabled: Boolean) {
    runCatching {
        val clazz = Class.forName("com.android.purebilibili.core.util.CrashReporter")
        val instance = clazz.getField("INSTANCE").get(null)
        clazz.getMethod("setEnabled", Boolean::class.javaPrimitiveType).invoke(instance, enabled)
    }
}
