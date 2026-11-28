package com.android.purebilibili.core.platform

data class PortableStorageConfig(
    val rootDir: String,
    val configDir: String,
    val dbDir: String,
    val cacheDir: String,
    val imageCacheDir: String,
    val downloadsDir: String,
    val logsDir: String,
    val configFile: String,
)

expect object AppPaths {
    fun configFile(context: PlatformContext, fileName: String): String
    fun dbFile(context: PlatformContext, fileName: String): String
    fun cacheDir(context: PlatformContext, name: String): String
    fun filesDir(context: PlatformContext, subDir: String = ""): String
    fun downloadsDir(context: PlatformContext): String
    fun logsDir(context: PlatformContext): String
}
