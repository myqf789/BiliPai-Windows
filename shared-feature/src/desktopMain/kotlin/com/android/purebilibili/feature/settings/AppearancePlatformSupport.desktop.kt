package com.android.purebilibili.feature.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.PlatformToastBridge
import java.awt.GraphicsEnvironment

@Composable
internal actual fun ConfigureAppearanceSystemBars() = Unit

@Composable
internal actual fun rememberPlatformSupportedDisplayModes(): List<PlatformDisplayModeOption> =
    remember {
        runCatching {
            if (GraphicsEnvironment.isHeadless()) return@runCatching emptyList()
            val device = GraphicsEnvironment.getLocalGraphicsEnvironment().defaultScreenDevice
            val current = device.displayMode
            device.displayModes
                .filter { it.width == current.width && it.height == current.height && it.refreshRate > 0 }
                .distinctBy { it.refreshRate }
                .sortedByDescending { it.refreshRate }
                .map { mode ->
                    PlatformDisplayModeOption(
                        modeId = mode.refreshRate,
                        label = "${mode.refreshRate} Hz · ${mode.width} × ${mode.height}",
                    )
                }
        }.getOrDefault(emptyList())
    }

internal actual fun applyPlatformPreferredDisplayMode(
    context: PlatformContext,
    modeId: Int,
) {
    // Desktop window refresh rate is managed by Windows DWM / display settings.
}

internal actual fun restartPlatformApp(context: PlatformContext) {
    PlatformToastBridge.show(context, "语言设置已保存，请重新启动应用以完整生效")
}
