package com.android.purebilibili.feature.dynamic.components

import coil3.Image

internal expect fun supportsUltraHdrWindowBoost(): Boolean

internal expect fun resolveUltraHdrWindowColorMode(
    hasGainmap: Boolean,
    boostEnabled: Boolean,
    isDismissing: Boolean,
): Int

internal expect fun imageHasUltraHdrGainmap(image: Image?): Boolean
