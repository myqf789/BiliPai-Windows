package com.android.purebilibili.feature.video.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import com.android.purebilibili.core.ui.LocalAppDialogExitRunning
import com.android.purebilibili.core.ui.LocalVisualWorkAllowed

@Composable
actual fun rememberPlayerPopupHostActive(onDismiss: () -> Unit): Boolean {
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val exiting = LocalAppDialogExitRunning.current || !LocalVisualWorkAllowed.current ||
        lifecycle == Lifecycle.State.DESTROYED
    val dismiss by rememberUpdatedState(onDismiss)
    LaunchedEffect(exiting) { if (exiting) dismiss() }
    return !exiting && lifecycle.isAtLeast(Lifecycle.State.RESUMED)
}
