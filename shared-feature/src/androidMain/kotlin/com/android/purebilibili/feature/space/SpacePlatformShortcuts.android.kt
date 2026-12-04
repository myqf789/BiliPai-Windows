package com.android.purebilibili.feature.space

import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.drawable.Icon
import android.net.Uri
import com.android.purebilibili.core.platform.PlatformContext

internal actual fun canPinSpaceShortcuts(context: PlatformContext): Boolean =
    context.getSystemService(ShortcutManager::class.java)?.isRequestPinShortcutSupported == true

internal actual fun pinSpaceShortcut(context: PlatformContext, mid: Long, name: String): Boolean {
    val manager = context.getSystemService(ShortcutManager::class.java) ?: return false
    val mainActivityClass = runCatching {
        Class.forName("com.android.purebilibili.MainActivity")
    }.getOrNull() ?: return false
    val intent = Intent(context, mainActivityClass)
        .setAction(Intent.ACTION_VIEW)
        .setData(Uri.parse("https://space.bilibili.com/$mid"))
    return manager.requestPinShortcut(
        ShortcutInfo.Builder(context, "space_$mid")
            .setShortLabel(name)
            .setIcon(Icon.createWithResource(context, context.applicationInfo.icon))
            .setIntent(intent)
            .build(),
        null,
    )
}
