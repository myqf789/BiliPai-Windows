package com.android.purebilibili.core.store.home

import com.android.purebilibili.core.platform.PlatformContext
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import com.android.purebilibili.core.store.LiquidGlassReadabilityMode
import com.android.purebilibili.core.store.settingsDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

val liquidGlassReadabilityModePreferencesKey =
    intPreferencesKey("liquid_glass_readability_mode")

enum class GlassPopupPalette(val value: Int, val label: String) {
    DOCK(0, "原有底色"),
    THEME_FROSTED(1, "主题磨砂");

    companion object {
        fun fromValue(value: Int): GlassPopupPalette = entries.firstOrNull { it.value == value } ?: DOCK
    }
}

enum class GlassMotionStyle(val value: Int, val label: String) {
    STANDARD(0, "标准"),
    ELASTIC(1, "弹性");

    companion object {
        fun fromValue(value: Int): GlassMotionStyle = entries.firstOrNull { it.value == value } ?: STANDARD
    }
}

val glassDockMotionStylePreferencesKey = intPreferencesKey("liquid_glass_dock_motion_style")

val glassPopupMotionStylePreferencesKey = intPreferencesKey("liquid_glass_popup_motion_style")

val glassPopupPalettePreferencesKey = intPreferencesKey("liquid_glass_popup_palette")
val progressiveBlurRendererPreferencesKey = intPreferencesKey("progressive_blur_renderer")

object LiquidGlassSettingsStore {
    fun observeProgressiveBlurRenderer(context: PlatformContext): Flow<ProgressiveBlurRenderer> =
        context.settingsDataStore.data.map {
            ProgressiveBlurRenderer.fromValue(it[progressiveBlurRendererPreferencesKey] ?: 0)
        }.distinctUntilChanged()

    suspend fun setProgressiveBlurRenderer(context: PlatformContext, renderer: ProgressiveBlurRenderer) {
        context.settingsDataStore.edit { it[progressiveBlurRendererPreferencesKey] = renderer.value }
    }

    fun observeDockMotionStyle(context: PlatformContext): Flow<GlassMotionStyle> =
        context.settingsDataStore.data.map {
            GlassMotionStyle.fromValue(it[glassDockMotionStylePreferencesKey] ?: GlassMotionStyle.STANDARD.value)
        }.distinctUntilChanged()

    suspend fun setDockMotionStyle(context: PlatformContext, style: GlassMotionStyle) {
        context.settingsDataStore.edit { it[glassDockMotionStylePreferencesKey] = style.value }
    }

    fun observePopupMotionStyle(context: PlatformContext): Flow<GlassMotionStyle> =
        context.settingsDataStore.data.map {
            GlassMotionStyle.fromValue(it[glassPopupMotionStylePreferencesKey] ?: GlassMotionStyle.ELASTIC.value)
        }.distinctUntilChanged()

    suspend fun setPopupMotionStyle(context: PlatformContext, style: GlassMotionStyle) {
        context.settingsDataStore.edit { it[glassPopupMotionStylePreferencesKey] = style.value }
    }

    fun observePopupPalette(context: PlatformContext): Flow<GlassPopupPalette> =
        context.settingsDataStore.data.map {
            GlassPopupPalette.fromValue(it[glassPopupPalettePreferencesKey] ?: GlassPopupPalette.DOCK.value)
        }.distinctUntilChanged()

    suspend fun setPopupPalette(context: PlatformContext, palette: GlassPopupPalette) {
        context.settingsDataStore.edit { it[glassPopupPalettePreferencesKey] = palette.value }
    }

    fun observeReadabilityMode(context: PlatformContext): Flow<LiquidGlassReadabilityMode> =
        context.settingsDataStore.data
            .map { preferences ->
                LiquidGlassReadabilityMode.fromValue(
                    preferences[liquidGlassReadabilityModePreferencesKey]
                        ?: LiquidGlassReadabilityMode.STABLE.value
                )
            }
            .distinctUntilChanged()

    suspend fun setReadabilityMode(
        context: PlatformContext,
        mode: LiquidGlassReadabilityMode,
    ) {
        context.settingsDataStore.edit { preferences ->
            preferences[liquidGlassReadabilityModePreferencesKey] = mode.value
        }
    }
}
