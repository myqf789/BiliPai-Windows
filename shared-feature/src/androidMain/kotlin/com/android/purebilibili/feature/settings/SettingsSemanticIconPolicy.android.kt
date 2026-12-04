package com.android.purebilibili.feature.settings

import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import com.android.purebilibili.core.store.SettingsIconGlyphs

internal fun SettingsIconGlyphs.selectResource(
    @DrawableRes phosphor: Int,
    @DrawableRes original: Int,
): Int = if (this == SettingsIconGlyphs.ORIGINAL) original else phosphor

@Composable
@ReadOnlyComposable
internal fun settingsIconResource(@DrawableRes phosphor: Int, @DrawableRes original: Int): Int =
    currentSettingsIconGlyphs().selectResource(phosphor, original)

@Composable
fun rememberSettingsVector(@DrawableRes phosphor: Int, @DrawableRes original: Int): ImageVector =
    rememberSettingsVector(settingsIconResource(phosphor, original))

@Composable
fun rememberSettingsVector(
    @DrawableRes phosphor: Int,
    original: @Composable () -> ImageVector,
): ImageVector = if (currentSettingsIconGlyphs() == SettingsIconGlyphs.ORIGINAL) {
    original()
} else {
    rememberSettingsVector(phosphor)
}

@Composable
fun rememberSettingsVector(
    drawableResId: Int,
): ImageVector = ImageVector.vectorResource(drawableResId)
