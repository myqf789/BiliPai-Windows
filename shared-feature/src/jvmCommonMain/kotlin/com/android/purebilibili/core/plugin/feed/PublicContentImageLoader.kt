package com.android.purebilibili.core.plugin.feed

import coil3.ImageLoader
import com.android.purebilibili.core.platform.PlatformContext

/**
 * Separate loader/cache prevents RSS previews from falling back to the account image client.
 */
expect object PublicContentImageLoader {
    fun forLinkPreview(context: PlatformContext): ImageLoader
    fun get(context: PlatformContext): ImageLoader
    fun trimMemory(clear: Boolean)
    fun clearMemoryCache()
}
