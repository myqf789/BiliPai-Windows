package com.android.purebilibili.feature.home.components.cards

import androidx.compose.ui.graphics.Color
import androidx.palette.graphics.Palette
import com.android.purebilibili.feature.common.ColorSwatchesBucket
import com.android.purebilibili.feature.common.selectRepresentativeSwatchColor

/** Android [Palette.Swatch] adapter preserving unit-test coverage for swatch clustering. */
internal fun VideoCardCoverColorStore.resolveRepresentativeSwatch(swatches: List<Palette.Swatch>): Palette.Swatch? {
    if (swatches.isEmpty()) return null
    val selectedColor: Color = selectRepresentativeSwatchColor(
        swatches.map { ColorSwatchesBucket(rgb = it.rgb, population = it.population) }
    ) ?: return null
    val targetRgb = (selectedColor.value shr 32).toInt()
    return swatches.firstOrNull { it.rgb == targetRgb }
        ?: swatches.maxByOrNull { it.population }
}
