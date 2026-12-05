package com.android.purebilibili.feature.settings

import com.android.purebilibili.core.util.PinyinUtils

internal actual fun settingsPinyinMatches(text: String, query: String): Boolean =
    PinyinUtils.matches(text = text, query = query)
