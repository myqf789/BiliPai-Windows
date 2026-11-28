package com.android.purebilibili.feature.video.ambient

data class AmbientSettings(
    val enabled: Boolean = false,
    val strength: Int = 1,
    val powerSaving: Boolean = false,
) {
    val opacity: Float get() = when (strength) { 0 -> 0.18f; 2 -> 0.42f; else -> 0.30f }
}
