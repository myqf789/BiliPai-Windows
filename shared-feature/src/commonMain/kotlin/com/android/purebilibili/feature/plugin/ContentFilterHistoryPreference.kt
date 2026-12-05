package com.android.purebilibili.feature.plugin

import com.android.purebilibili.core.ui.components.AppPreference
import com.android.purebilibili.feature.settings.SettingsIconRole
import com.android.purebilibili.feature.settings.SettingsNavigationContainerOrigin
import com.android.purebilibili.feature.settings.rememberFeatureString
import com.android.purebilibili.feature.settings.rememberSettingsSemanticIcon
import com.android.purebilibili.navigation3.BiliPaiNavKey

@androidx.compose.runtime.Composable
fun ContentFilterHistoryPreference(
    onClick: () -> Unit,
) {
    SettingsNavigationContainerOrigin(
        target = BiliPaiNavKey.ContentFilterHistory,
        onClick = onClick,
    ) { contentModifier, open ->
        AppPreference(
            title = rememberFeatureString("filtered_content_history_title"),
            subtitle = rememberFeatureString("filtered_content_history_entry"),
            icon = rememberSettingsSemanticIcon(SettingsIconRole.CONTENT_FILTER_HISTORY),
            contentModifier = contentModifier,
            onClick = open,
        )
    }
}
