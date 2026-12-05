package com.android.purebilibili.feature.settings

import com.android.purebilibili.core.store.ThemeRoleOverrides

enum class ThemeRoleColorTarget(val labelKey: String) {
    LIGHT_BACKGROUND("appearance_theme_light_background"),
    LIGHT_PRIMARY_TEXT("appearance_theme_light_primary_text"),
    LIGHT_SECONDARY_TEXT("appearance_theme_light_secondary_text"),
    LIGHT_CONTROL("appearance_theme_light_control"),
    DARK_BACKGROUND("appearance_theme_dark_background"),
    DARK_PRIMARY_TEXT("appearance_theme_dark_primary_text"),
    DARK_SECONDARY_TEXT("appearance_theme_dark_secondary_text"),
    DARK_CONTROL("appearance_theme_dark_control");

    fun read(overrides: ThemeRoleOverrides): String = when (this) {
        LIGHT_BACKGROUND -> overrides.light.backgroundHex
        LIGHT_PRIMARY_TEXT -> overrides.light.primaryTextHex
        LIGHT_SECONDARY_TEXT -> overrides.light.secondaryTextHex
        LIGHT_CONTROL -> overrides.light.controlAccentHex
        DARK_BACKGROUND -> overrides.dark.backgroundHex
        DARK_PRIMARY_TEXT -> overrides.dark.primaryTextHex
        DARK_SECONDARY_TEXT -> overrides.dark.secondaryTextHex
        DARK_CONTROL -> overrides.dark.controlAccentHex
    }

    fun write(overrides: ThemeRoleOverrides, hex: String): ThemeRoleOverrides {
        return when (this) {
            LIGHT_BACKGROUND -> overrides.copy(light = overrides.light.copy(backgroundHex = hex))
            LIGHT_PRIMARY_TEXT -> overrides.copy(light = overrides.light.copy(primaryTextHex = hex))
            LIGHT_SECONDARY_TEXT -> overrides.copy(light = overrides.light.copy(secondaryTextHex = hex))
            LIGHT_CONTROL -> overrides.copy(light = overrides.light.copy(controlAccentHex = hex))
            DARK_BACKGROUND -> overrides.copy(dark = overrides.dark.copy(backgroundHex = hex))
            DARK_PRIMARY_TEXT -> overrides.copy(dark = overrides.dark.copy(primaryTextHex = hex))
            DARK_SECONDARY_TEXT -> overrides.copy(dark = overrides.dark.copy(secondaryTextHex = hex))
            DARK_CONTROL -> overrides.copy(dark = overrides.dark.copy(controlAccentHex = hex))
        }
    }
}
