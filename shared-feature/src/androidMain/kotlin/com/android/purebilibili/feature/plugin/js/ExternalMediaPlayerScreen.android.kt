package com.android.purebilibili.feature.plugin.js

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.android.purebilibili.core.platform.LocalPlatformContext
import com.android.purebilibili.core.platform.ExternalWebPresenter
import com.android.purebilibili.core.platform.WebPresentationRequest
import com.android.purebilibili.core.plugin.js.ExternalMediaLaunchStore
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppScaffold
import com.android.purebilibili.core.ui.AppTopBar
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.ui.rememberAppBackIcon

@OptIn(ExperimentalMaterial3Api::class)
@Composable
actual fun ExternalMediaPlayerScreen(
    launchId: String,
    onBack: () -> Unit,
) {
    if (ExternalMediaPlayerAndroidHooks.androidScreen == null) {
        runCatching {
            val clazz = Class.forName("com.android.purebilibili.feature.plugin.js.AndroidExternalMediaPlayerRegistrar")
            clazz.getDeclaredMethod("ensureRegistered").invoke(null)
        }
    }
    val delegate = ExternalMediaPlayerAndroidHooks.androidScreen
    if (delegate != null) {
        delegate(launchId, onBack)
        return
    }
    val context = LocalPlatformContext.current
    val request = ExternalMediaLaunchStore.get(launchId)
    val streamUrl = request?.streams?.getOrNull(request.selectedStreamIndex)?.url
    AppScaffold(
        topBar = {
            AppTopBar(
                title = request?.title ?: "外部媒体",
                navigationIcon = {
                    AppIconButton(onClick = onBack) {
                        AppIcon(rememberAppBackIcon(), contentDescription = "返回")
                    }
                },
            )
        },
    ) { padding ->
        Box(
            modifier = Modifier.padding(padding).fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            if (streamUrl.isNullOrBlank()) {
                AppText("播放请求已失效，请从插件内容重新打开", color = AppContentColors.secondaryText())
            } else {
                AppTextButton(
                    onClick = {
                        ExternalWebPresenter.open(
                            context,
                            WebPresentationRequest(url = streamUrl, title = request.title),
                        )
                    },
                ) { AppText("在外部播放器打开") }
            }
        }
    }
}
