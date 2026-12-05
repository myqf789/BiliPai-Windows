package com.android.purebilibili.feature.dynamic.components

import coil3.Image

internal actual fun supportsUltraHdrWindowBoost(): Boolean = false

internal actual fun resolveUltraHdrWindowColorMode(
    hasGainmap: Boolean,
    boostEnabled: Boolean,
    isDismissing: Boolean,
): Int = 0

internal actual fun imageHasUltraHdrGainmap(image: Image?): Boolean = false
