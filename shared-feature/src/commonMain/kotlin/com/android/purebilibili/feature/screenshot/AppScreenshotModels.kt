package com.android.purebilibili.feature.screenshot


enum class AppScreenshotGestureMode(val value: Int, val label: String, val description: String) {
    TOP_RIGHT_TWO_FINGER_LONG_PRESS(
        value = 0,
        label = "右上角双指长按",
        description = "双指按住右上角约 0.6 秒，避免和系统三指截图冲突"
    ),
    THREE_FINGER_SWIPE_DOWN(
        value = 1,
        label = "三指下滑",
        description = "可能与部分国产系统截图手势冲突"
    ),
    DISABLED(
        value = 2,
        label = "关闭",
        description = "关闭手势触发，仅保留设置开关"
    );

    companion object {
        fun fromValue(value: Int): AppScreenshotGestureMode =
            entries.find { it.value == value } ?: TOP_RIGHT_TWO_FINGER_LONG_PRESS
    }
}
