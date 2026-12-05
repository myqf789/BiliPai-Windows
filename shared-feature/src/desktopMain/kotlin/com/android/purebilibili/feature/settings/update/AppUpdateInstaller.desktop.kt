package com.android.purebilibili.feature.settings

import com.android.purebilibili.core.platform.PlatformContext
import java.awt.Desktop
import java.io.File

actual fun installDownloadedAppUpdate(
    context: PlatformContext,
    apkFile: File,
): AppUpdateInstallAction {
    require(apkFile.exists()) { "安装包文件不存在: ${apkFile.absolutePath}" }
    runCatching {
        if (Desktop.isDesktopSupported()) {
            Desktop.getDesktop().open(apkFile)
        }
    }
    return AppUpdateInstallAction.START_INSTALL
}
