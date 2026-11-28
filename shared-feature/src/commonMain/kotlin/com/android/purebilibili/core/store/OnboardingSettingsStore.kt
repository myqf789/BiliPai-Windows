package com.android.purebilibili.core.store

import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.theme.AppUiStyle

suspend fun applyOnboardingRecommendedUiStyle(context: PlatformContext) {
    SettingsManager.setUiStyle(context, AppUiStyle.MATERIAL3)
}
