@file:JvmName("PlayerPresentationPolicyAndroidKt")

package com.android.purebilibili.core.util

import android.content.pm.ActivityInfo

fun resolvePlayerAxisOrientationRequest(
    requestedOrientation: Int,
    usesInWindowFullscreen: Boolean,
): Int = resolveEffectivePlayerRequestedOrientation(
    requestedOrientation = requestedOrientation,
    usesInWindowFullscreen = usesInWindowFullscreen,
)

fun isPlayerAxisOrientationRequestValue(requestedOrientation: Int): Boolean {
    return requestedOrientation != ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED &&
        requestedOrientation != ActivityInfo.SCREEN_ORIENTATION_LOCKED &&
        requestedOrientation != ActivityInfo.SCREEN_ORIENTATION_BEHIND
}
