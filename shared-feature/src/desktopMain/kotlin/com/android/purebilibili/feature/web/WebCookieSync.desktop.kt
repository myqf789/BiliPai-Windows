package com.android.purebilibili.feature.web

import com.android.purebilibili.core.network.AccountCookieSession
import com.android.purebilibili.core.network.AccountCookieStore
import com.android.purebilibili.core.platform.AppPaths
import com.android.purebilibili.core.platform.AppRuntimeContext
import java.io.File

/**
 * Desktop keeps Bilibili session cookies scoped inside `AccountCookieStore` (portable `data/config/`),
 * and exposes an isolated WebView2 session marker without writing to user AppData.
 */
actual fun syncBilibiliLoginCookies() {
    val ctx = AppRuntimeContext.getOrNull() ?: return
    val cookies = runCatching {
        AccountCookieStore.read(ctx, AccountCookieSession.main())
    }.getOrNull().orEmpty()
    val stateFile = File(AppPaths.cacheDir(ctx, "webview2_temp"), "session_cookies.sync")
    runCatching {
        stateFile.parentFile?.mkdirs()
        if (cookies.isEmpty()) {
            if (stateFile.exists()) stateFile.delete()
        } else {
            stateFile.writeText(cookies.keys.sorted().joinToString(","), Charsets.UTF_8)
        }
    }
}
