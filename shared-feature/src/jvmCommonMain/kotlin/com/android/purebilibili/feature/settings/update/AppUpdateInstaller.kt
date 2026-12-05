package com.android.purebilibili.feature.settings

import com.android.purebilibili.core.platform.PlatformContext
import java.io.File

expect fun installDownloadedAppUpdate(
    context: PlatformContext,
    apkFile: File,
): AppUpdateInstallAction
