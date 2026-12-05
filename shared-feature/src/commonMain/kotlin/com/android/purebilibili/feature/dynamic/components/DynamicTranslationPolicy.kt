package com.android.purebilibili.feature.dynamic.components

import com.android.purebilibili.feature.video.ui.components.shouldOfferCommentTranslation

internal fun shouldOfferDynamicTranslation(text: String): Boolean {
    if (text.isBlank()) return false
    return shouldOfferCommentTranslation(
        switch = null,
        message = text,
        oid = 1L,
        rpid = 1L,
    )
}
