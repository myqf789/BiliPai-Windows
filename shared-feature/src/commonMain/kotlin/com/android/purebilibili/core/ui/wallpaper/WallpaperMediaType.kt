package com.android.purebilibili.core.ui.wallpaper

import androidx.compose.runtime.Composable

/** Legacy imports use .img; inspect their headers before admitting them to static glass. */
@Composable
expect fun rememberIsStaticWallpaper(uri: String): Boolean
