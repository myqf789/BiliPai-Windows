package com.android.purebilibili.feature.login

import com.android.purebilibili.core.platform.PlatformContext

internal expect fun serializeJsonRulePrefsXml(context: PlatformContext): String?

internal expect fun parseJsonRuleEnabledStates(xml: String?): Map<String, Boolean>
