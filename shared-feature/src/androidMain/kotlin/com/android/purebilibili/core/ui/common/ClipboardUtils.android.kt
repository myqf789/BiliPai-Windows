package com.android.purebilibili.core.ui.common

import android.content.ClipData
import android.content.ClipboardManager

fun ClipboardManager.readPrimaryClipOrNull(): ClipData? =
    try {
        primaryClip
    } catch (_: SecurityException) {
        null
    }
