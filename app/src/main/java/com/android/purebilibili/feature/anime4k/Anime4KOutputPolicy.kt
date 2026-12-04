package com.android.purebilibili.feature.anime4k

import android.app.ActivityManager
import android.content.Context

fun isAnime4KGles3Available(context: Context): Boolean {
    val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
    return (activityManager?.deviceConfigurationInfo?.reqGlEsVersion ?: 0) >= 0x30000
}
