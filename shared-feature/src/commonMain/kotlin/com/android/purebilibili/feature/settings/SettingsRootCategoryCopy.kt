package com.android.purebilibili.feature.settings

internal fun SettingsRootCategory.titleKey(): String = when (canonicalSettingsRootCategory(this)) {
    SettingsRootCategory.APPEARANCE_THEME -> "settings_category_appearance_title"
    SettingsRootCategory.ANIMATION_HAPTICS -> "animation_effects_title"
    SettingsRootCategory.PLAYBACK_QUALITY -> "settings_category_playback_title"
    SettingsRootCategory.HOME_RECOMMENDATION -> "settings_category_home_title"
    SettingsRootCategory.NAVIGATION_INTERACTION -> "settings_category_navigation_title"
    SettingsRootCategory.PRIVACY_PERMISSION -> "settings_category_privacy_title"
    SettingsRootCategory.STORAGE_BACKUP -> "settings_category_storage_title"
    SettingsRootCategory.PLUGINS_EXTENSIONS -> "settings_category_plugins_title"
    SettingsRootCategory.GAMEPAD_CONTROL -> "settings_category_gamepad_title"
    SettingsRootCategory.SYSTEM_ABOUT -> "settings_category_support_title"
    else -> "settings_title"
}

internal fun SettingsRootCategory.subtitleKey(): String = when (canonicalSettingsRootCategory(this)) {
    SettingsRootCategory.APPEARANCE_THEME -> "settings_category_appearance_summary"
    SettingsRootCategory.ANIMATION_HAPTICS -> "settings_category_animation_summary"
    SettingsRootCategory.PLAYBACK_QUALITY -> "settings_category_playback_summary"
    SettingsRootCategory.HOME_RECOMMENDATION -> "settings_category_home_summary"
    SettingsRootCategory.NAVIGATION_INTERACTION -> "settings_category_navigation_summary"
    SettingsRootCategory.PRIVACY_PERMISSION -> "settings_category_privacy_summary"
    SettingsRootCategory.STORAGE_BACKUP -> "settings_category_storage_summary"
    SettingsRootCategory.PLUGINS_EXTENSIONS -> "settings_category_plugins_summary"
    SettingsRootCategory.GAMEPAD_CONTROL -> "settings_category_gamepad_summary"
    SettingsRootCategory.SYSTEM_ABOUT -> "settings_category_support_summary"
    else -> "settings_title"
}
