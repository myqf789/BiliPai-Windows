package com.android.purebilibili.core.platform

import java.io.File

actual object AppPaths {
    actual fun configFile(context: PlatformContext, fileName: String): String {
        val dir = File(context.appScopeContext().filesDir, "datastore")
        dir.mkdirs()
        return File(dir, fileName).absolutePath
    }

    actual fun dbFile(context: PlatformContext, fileName: String): String =
        context.appScopeContext().getDatabasePath(fileName).absolutePath

    actual fun cacheDir(context: PlatformContext, name: String): String {
        val dir = File(context.appScopeContext().cacheDir, name)
        dir.mkdirs()
        return dir.absolutePath
    }

    actual fun filesDir(context: PlatformContext, subDir: String): String {
        val base = context.appScopeContext().filesDir
        val dir = if (subDir.isBlank()) base else File(base, subDir)
        dir.mkdirs()
        return dir.absolutePath
    }

    actual fun downloadsDir(context: PlatformContext): String {
        val base = context.appScopeContext().getExternalFilesDir(null) ?: context.appScopeContext().filesDir
        val dir = File(base, "downloads")
        dir.mkdirs()
        return dir.absolutePath
    }

    actual fun logsDir(context: PlatformContext): String {
        val dir = File(context.appScopeContext().filesDir, "logs")
        dir.mkdirs()
        return dir.absolutePath
    }
}
