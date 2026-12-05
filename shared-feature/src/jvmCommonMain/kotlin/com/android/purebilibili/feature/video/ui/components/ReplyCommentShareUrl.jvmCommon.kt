package com.android.purebilibili.feature.video.ui.components

import java.net.URLEncoder

internal actual fun urlEncodeReplyUriParam(value: String): String =
    URLEncoder.encode(value, "UTF-8")
