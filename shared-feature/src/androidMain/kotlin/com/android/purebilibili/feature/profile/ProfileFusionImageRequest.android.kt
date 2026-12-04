package com.android.purebilibili.feature.profile

import coil3.request.ImageRequest
import coil3.request.allowHardware

internal actual fun ImageRequest.Builder.buildForProfileFusion(): ImageRequest =
    allowHardware(false).build()
