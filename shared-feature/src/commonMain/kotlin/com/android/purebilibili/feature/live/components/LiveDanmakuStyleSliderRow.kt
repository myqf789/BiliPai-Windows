package com.android.purebilibili.feature.live.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.android.purebilibili.feature.video.ui.components.DanmakuSettingsSlider

@Composable
fun LiveDanmakuStyleSliderRow(
    label: String,
    valueText: (Float) -> String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    defaultValue: Float,
    onValuePreview: (Float) -> Unit,
    onValueChangeFinished: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    DanmakuSettingsSlider(
        label = label,
        valueText = valueText,
        value = value,
        valueRange = valueRange,
        steps = steps,
        defaultValue = defaultValue,
        onValuePreview = onValuePreview,
        onValueChangeFinished = onValueChangeFinished,
        modifier = modifier,
    )
}
