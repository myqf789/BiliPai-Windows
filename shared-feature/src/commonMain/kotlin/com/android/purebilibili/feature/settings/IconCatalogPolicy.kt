package com.android.purebilibili.feature.settings

import com.android.purebilibili.core.store.AppIconAppearance
import com.android.purebilibili.core.store.BILIPAI_THEME_ICON_KEY
import com.android.purebilibili.core.store.DEFAULT_BILIPAI_THEME_ICON_INDEX

data class IconOption(
    val nameKey: String,
    val key: String,
    val descKey: String,
    val iconName: String,
)

data class IconGroup(
    val titleKey: String,
    val icons: List<IconOption>,
)

fun getIconGroups(): List<IconGroup> = listOf(
    IconGroup(
        titleKey = "icon_group_featured",
        icons = listOf(
            IconOption("icon_blue_snow_maid", "icon_blue_snow_maid", "icon_blue_snow_maid_description", "ic_launcher_blue_snow_maid_round"),
            IconOption("icon_blue_snow_maid_announcement", "icon_blue_snow_maid_announcement", "icon_blue_snow_maid_announcement_description", "ic_launcher_blue_snow_maid_announcement_round"),
            IconOption("icon_blue_snow_maid_front", "icon_blue_snow_maid_front", "icon_blue_snow_maid_front_description", "ic_launcher_blue_snow_maid_front_round"),
            IconOption("icon_3d", "icon_3d", "icon_3d_description", "ic_launcher_3d_round"),
            IconOption("icon_bilipai", "icon_bilipai", "icon_bilipai_description", "ic_launcher_bilipai_round"),
            IconOption("icon_bilipai_pink", "icon_bilipai_pink", "icon_bilipai_pink_description", "ic_launcher_bilipai_pink_round"),
            IconOption("icon_bilipai_white", "icon_bilipai_white", "icon_bilipai_white_description", "ic_launcher_bilipai_white_round"),
            IconOption("icon_bilipai_theme", "icon_bilipai_theme", "icon_bilipai_theme_description", "ic_bilipai_theme_017"),
            IconOption("icon_bilipai_monet", "icon_bilipai_monet", "icon_bilipai_monet_description", "ic_launcher_bilipai_monet_round"),
        ),
    )
)

fun resolveIconOptionPreviewName(
    iconKey: String,
    appearance: AppIconAppearance,
    themeIconIndex: Int = DEFAULT_BILIPAI_THEME_ICON_INDEX,
): String {
    if (iconKey == BILIPAI_THEME_ICON_KEY) {
        val safeIndex = themeIconIndex.coerceAtLeast(0).toString().padStart(3, '0')
        return "ic_bilipai_theme_$safeIndex"
    }
    return when (iconKey to appearance) {
        "icon_3d" to AppIconAppearance.LIGHT -> "ic_launcher_3d_light_round"
        "icon_3d" to AppIconAppearance.DARK -> "ic_launcher_3d_dark_round"
        "icon_blue_snow_maid" to AppIconAppearance.LIGHT -> "ic_launcher_blue_snow_maid_light_round"
        "icon_blue_snow_maid" to AppIconAppearance.DARK -> "ic_launcher_blue_snow_maid_dark_round"
        "icon_blue_snow_maid_announcement" to AppIconAppearance.LIGHT -> "ic_launcher_blue_snow_maid_announcement_light_round"
        "icon_blue_snow_maid_announcement" to AppIconAppearance.DARK -> "ic_launcher_blue_snow_maid_announcement_dark_round"
        "icon_blue_snow_maid_front" to AppIconAppearance.LIGHT -> "ic_launcher_blue_snow_maid_front_light_round"
        "icon_blue_snow_maid_front" to AppIconAppearance.DARK -> "ic_launcher_blue_snow_maid_front_dark_round"
        else -> getIconGroups()
            .flatMap { it.icons }
            .firstOrNull { it.key == iconKey }
            ?.iconName
            ?: "ic_launcher_bilipai_round"
    }
}
