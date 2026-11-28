package com.android.purebilibili.core.platform

expect object PlatformUriInputResolver {
    fun resolve(
        context: PlatformContext,
        uriString: String,
        defaultFileName: String = "upload.bin",
    ): PlatformInputSource?
}
