package com.android.purebilibili.feature.web

import android.webkit.CookieManager
import com.android.purebilibili.core.network.AccountCookieSession
import com.android.purebilibili.core.network.AccountCookieStore
import com.android.purebilibili.core.platform.AppRuntimeContext

actual fun syncBilibiliLoginCookies() {
    val ctx = AppRuntimeContext.getOrNull() ?: return
    val cookies = runCatching {
        AccountCookieStore.read(ctx, AccountCookieSession.main())
    }.getOrNull().orEmpty()

    val manager = CookieManager.getInstance()
    manager.setAcceptCookie(true)
    val target = "https://www.bilibili.com"
    if (cookies.isEmpty()) {
        for (name in WEB_LOGIN_COOKIE_NAMES) {
            manager.setCookie(target, "$name=; Domain=.bilibili.com; Path=/; Max-Age=0")
        }
    } else {
        for ((name, value) in cookies) {
            manager.setCookie(target, "$name=$value; Domain=.bilibili.com; Path=/")
        }
        for (name in WEB_LOGIN_COOKIE_NAMES) {
            if (name !in cookies) {
                manager.setCookie(target, "$name=; Domain=.bilibili.com; Path=/; Max-Age=0")
            }
        }
    }
    manager.flush()
}

private val WEB_LOGIN_COOKIE_NAMES = setOf(
    "SESSDATA",
    "bili_jct",
    "DedeUserID",
    "DedeUserID__ckMd5",
    "sid",
    "ac_time_value",
    "buvid3",
    "buvid4",
)
