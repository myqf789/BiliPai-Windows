package com.android.purebilibili.feature.plugin

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ProcessLifecycleOwner

internal actual fun isEyeProtectionAppInForeground(): Boolean =
    ProcessLifecycleOwner.get()
        .lifecycle.currentState
        .isAtLeast(Lifecycle.State.STARTED)
