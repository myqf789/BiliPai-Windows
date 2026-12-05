package com.android.purebilibili.navigation3

internal actual fun isExternalWebNavUrl(url: String): Boolean =
    com.android.purebilibili.feature.web.shouldOpenWebUrlExternally(url)
