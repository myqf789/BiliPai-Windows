package com.android.purebilibili.core.ui.adaptive

import android.view.KeyEvent

actual fun formatUnknownKeyCodeLabel(keyCode: Int): String =
    KeyEvent.keyCodeToString(keyCode).removePrefix("KEYCODE_")
