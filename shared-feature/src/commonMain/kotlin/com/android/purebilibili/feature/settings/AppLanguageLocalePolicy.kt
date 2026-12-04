package com.android.purebilibili.feature.settings

import com.android.purebilibili.core.bridge.AppLocaleAndNightModeHooks

fun applyAppLanguage(appLanguage: AppLanguage) {
    AppLocaleAndNightModeHooks.onApplyLanguageValue(appLanguage.value)
}
