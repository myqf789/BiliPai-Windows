package com.android.purebilibili.feature.dynamic.components

import android.content.pm.ActivityInfo
import android.os.Build
import coil3.BitmapImage
import coil3.Image

internal actual fun supportsUltraHdrWindowBoost(): Boolean =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE

internal actual fun resolveUltraHdrWindowColorMode(
    hasGainmap: Boolean,
    boostEnabled: Boolean,
    isDismissing: Boolean,
): Int {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
        hasGainmap &&
        boostEnabled &&
        !isDismissing
    ) {
        ActivityInfo.COLOR_MODE_HDR
    } else {
        ActivityInfo.COLOR_MODE_DEFAULT
    }
}

internal actual fun imageHasUltraHdrGainmap(image: Image?): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return false
    val bitmap = (image as? BitmapImage)?.bitmap ?: return false
    return bitmap.hasGainmap()
}
