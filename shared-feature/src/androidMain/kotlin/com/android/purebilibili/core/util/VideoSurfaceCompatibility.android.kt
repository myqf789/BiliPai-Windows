package com.android.purebilibili.core.util

import android.os.Build

actual fun prefersTextureVideoSurface(): Boolean =
    prefersTextureVideoSurface(
        sdkInt = Build.VERSION.SDK_INT,
        manufacturer = Build.MANUFACTURER,
        brand = Build.BRAND,
    )

fun prefersTextureVideoSurface(
    sdkInt: Int = Build.VERSION.SDK_INT,
    manufacturer: String? = Build.MANUFACTURER,
    brand: String? = Build.BRAND,
): Boolean = sdkInt == 33 &&
    (manufacturer.equals("vivo", ignoreCase = true) ||
        brand.equals("vivo", ignoreCase = true) || brand.equals("iQOO", ignoreCase = true) ||
        manufacturer.equals("Xiaomi", ignoreCase = true) ||
        brand.equals("Xiaomi", ignoreCase = true) || brand.equals("Redmi", ignoreCase = true) ||
        brand.equals("POCO", ignoreCase = true))
