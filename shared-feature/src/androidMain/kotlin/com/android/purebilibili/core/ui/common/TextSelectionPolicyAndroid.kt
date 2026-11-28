package com.android.purebilibili.core.ui.common

import android.content.Intent

fun TextSelectionPolicy.createShareIntent(text: String, title: String = "分享文本"): Intent {
    val sendIntent = Intent().apply {
        action = Intent.ACTION_SEND
        putExtra(Intent.EXTRA_TEXT, text)
        type = "text/plain"
    }
    return Intent.createChooser(sendIntent, title)
}
