@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.android.purebilibili.feature.article

import com.android.purebilibili.core.platform.LocalPlatformContext
import com.android.purebilibili.core.platform.PlatformToastBridge
import com.android.purebilibili.core.ui.common.copyPlainTextToClipboard
import com.android.purebilibili.core.platform.PlatformShareBridge

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import com.android.purebilibili.core.ui.AppTopBar
import com.android.purebilibili.core.ui.ImmersiveAppScaffold
import com.android.purebilibili.core.ui.rememberAppBackIcon
import com.android.purebilibili.core.ui.rememberAppMoreIcon
import com.android.purebilibili.core.ui.components.*
import com.android.purebilibili.core.util.responsiveContentWidth
import com.android.purebilibili.data.model.response.ArticleCollectionInfo

@Composable
internal fun ArticleCollectionScreen(
    collectionId: Long,
    initialTitle: String,
    onBack: () -> Unit,
    onUserClick: (Long) -> Unit,
    onArticleClick: (Long, String) -> Unit,
    onOpenWeb: (String) -> Unit,
    modifier: Modifier = Modifier,
    currentArticleId: Long = 0L,
) {
    val context = LocalPlatformContext.current
    var showMenu by remember(collectionId) { mutableStateOf(false) }
    var resolvedTitle by remember(collectionId, initialTitle) { mutableStateOf(initialTitle) }
    val url = "https://www.bilibili.com/read/mobile-readlist/rl$collectionId"
    val seed = remember(collectionId, initialTitle) { ArticleCollectionInfo(id = collectionId, name = initialTitle) }
    ImmersiveAppScaffold(
        modifier = modifier,
        topBar = {
            AppTopBar(
                title = resolvedTitle.ifBlank { "专栏文集" },
                navigationIcon = { AppIconButton(onClick = onBack) { AppIcon(rememberAppBackIcon(), contentDescription = "返回") } },
                actions = {
                    AppGlassMenuAnchor(onOpen = { showMenu = true }) {
                        AppIconButton(onClick = { showMenu = true }) { AppIcon(rememberAppMoreIcon(), contentDescription = "更多文集操作") }
                        AppDropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                            AppDropdownMenuItem(text = { AppText("分享文集") }, onClick = {
                                showMenu = false
                                PlatformShareBridge.shareText(context, "${resolvedTitle.ifBlank { "专栏文集" }}\n$url", "分享文集")
                            })
                            AppDropdownMenuItem(text = { AppText("复制链接") }, onClick = {
                                showMenu = false
                                copyPlainTextToClipboard(context, url, "文集链接")
                                PlatformToastBridge.show(context, "已复制链接")
                            })
                            AppDropdownMenuItem(text = { AppText("浏览器打开") }, onClick = {
                                showMenu = false
                                onOpenWeb(url)
                            })
                        }
                    }
                },
            )
        },
    ) { padding ->
        com.android.purebilibili.core.ui.adaptive.AppHingeSafeContent(Modifier.fillMaxSize()) {
            ArticleCollectionContent(
                seed = seed,
                currentArticleId = currentArticleId,
                modifier = Modifier.fillMaxSize().padding(padding).responsiveContentWidth(),
                onAuthorClick = onUserClick,
                onTitleResolved = { resolvedTitle = it },
                onArticleClick = onArticleClick,
            )
        }
    }
}
