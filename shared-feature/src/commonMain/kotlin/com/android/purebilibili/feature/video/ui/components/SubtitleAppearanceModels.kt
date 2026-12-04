package com.android.purebilibili.feature.video.ui.components

const val SUBTITLE_APPEARANCE_TITLE = "字幕样式"

enum class SubtitlePlacement(val storedValue: String, val label: String) {
    BOTTOM("bottom", "底部"),
    TOP("top", "顶部"),
    ;

    companion object {
        fun fromStored(value: String?): SubtitlePlacement =
            entries.firstOrNull { it.storedValue == value } ?: BOTTOM
    }
}

data class PlayerSubtitleAppearance(
    val inlineFontScale: Float = 1f,
    val fullscreenFontScale: Float = 1.5f,
    val fontWeight: Int = 6,
    val strokeWidth: Float = 2f,
    val horizontalPadding: Int = 24,
    val bottomPadding: Int = 24,
    val backgroundOpacity: Float = 0.67f,
    val textColor: Int = 0xFFFFFFFF.toInt(),
    val strokeColor: Int = 0xFF000000.toInt(),
    val fontFileName: String = "",
    val fontDisplayName: String = "",
    val placement: SubtitlePlacement = SubtitlePlacement.BOTTOM,
)
