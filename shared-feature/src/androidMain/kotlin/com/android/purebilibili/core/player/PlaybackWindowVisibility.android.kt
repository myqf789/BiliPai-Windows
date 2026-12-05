package com.android.purebilibili.core.player

import android.app.Activity
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.app.MultiWindowModeChangedInfo
import androidx.core.app.PictureInPictureModeChangedInfo
import androidx.core.util.Consumer

fun Activity?.isInMultiWindowPlaybackMode(): Boolean =
    this != null && isInMultiWindowMode && !isInPictureInPictureMode

@Composable
actual fun rememberIsInMultiWindowPlaybackMode(): Boolean {
    val activity = LocalActivity.current
    var inMultiWindow by remember(activity) { mutableStateOf(activity.isInMultiWindowPlaybackMode()) }
    if (activity is ComponentActivity) {
        DisposableEffect(activity) {
            val multiWindowListener = Consumer<MultiWindowModeChangedInfo> {
                inMultiWindow = activity.isInMultiWindowPlaybackMode()
            }
            val pipListener = Consumer<PictureInPictureModeChangedInfo> {
                inMultiWindow = activity.isInMultiWindowPlaybackMode()
            }
            activity.addOnMultiWindowModeChangedListener(multiWindowListener)
            activity.addOnPictureInPictureModeChangedListener(pipListener)
            inMultiWindow = activity.isInMultiWindowPlaybackMode()
            onDispose {
                activity.removeOnMultiWindowModeChangedListener(multiWindowListener)
                activity.removeOnPictureInPictureModeChangedListener(pipListener)
            }
        }
    }
    return inMultiWindow
}
