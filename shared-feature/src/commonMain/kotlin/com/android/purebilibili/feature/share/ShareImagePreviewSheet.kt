package com.android.purebilibili.feature.share

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImagePainter
import coil3.compose.rememberAsyncImagePainter
import com.android.purebilibili.core.platform.LocalPlatformContext
import com.android.purebilibili.core.platform.platformSdkInt
import com.android.purebilibili.core.ui.AppModalBottomSheet
import com.android.purebilibili.core.ui.LocalNavigationBackHandler
import com.android.purebilibili.core.ui.LocalPredictiveBackGestureEnabled
import com.android.purebilibili.core.ui.adaptive.platformExternalImagePathDragSource
import com.android.purebilibili.core.ui.components.*
import com.android.purebilibili.core.ui.components.appVerticalScroll as verticalScroll
import com.android.purebilibili.core.ui.isAppInDarkTheme
import com.android.purebilibili.core.ui.motion.rememberExpandablePreviewMotion
import com.android.purebilibili.core.util.LocalWindowSizeClass
import com.android.purebilibili.feature.common.FeatureModalBackHandler
import com.android.purebilibili.feature.common.rememberFeatureStoragePermissionState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ShareImagePreviewSheet(
    document: ShareImageDocument,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    capturedPages: List<RenderedSharePage> = emptyList(),
    loadDocument: (suspend () -> ShareImageDocument)? = null,
) {
    val context = LocalPlatformContext.current
    val isDarkTheme = isAppInDarkTheme()
    val scope = rememberCoroutineScope()
    var footer by remember(document.key) { mutableStateOf(true) }
    var pages by remember(document.key) { mutableStateOf<List<RenderedSharePage>>(emptyList()) }
    var loading by remember(document.key) { mutableStateOf(true) }
    var busy by remember(document.key) { mutableStateOf(false) }
    var error by remember(document.key) { mutableStateOf<String?>(null) }
    var status by remember(document.key) { mutableStateOf<String?>(null) }
    val savedPaths = remember(document.key) { mutableSetOf<String>() }
    var retry by remember(document.key) { mutableIntStateOf(0) }

    suspend fun save() {
        if (busy || loading || pages.isEmpty()) return
        busy = true
        error = null
        try {
            val remaining = pages.filterNot { it.path in savedPaths }
            if (remaining.isNotEmpty()) {
                val ok = saveShareImagePages(context, remaining)
                check(ok) { "保存失败，请重试" }
                remaining.forEach { savedPaths += it.path }
            }
            status = "已保存 ${pages.size} 张图片"
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            error = failure.message ?: "保存失败"
        } finally {
            busy = false
        }
    }

    val permission = rememberFeatureStoragePermissionState { granted ->
        if (granted) scope.launch { save() }
    }

    LaunchedEffect(document, footer, retry, isDarkTheme) {
        loading = true
        pages = emptyList()
        error = null
        status = null
        savedPaths.clear()
        try {
            pages = capturedPages.ifEmpty {
                renderShareImages(context, loadDocument?.invoke() ?: document, footer, isDarkTheme)
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            error = failure.message ?: "生成图片失败，请重试"
        } finally {
            loading = false
        }
    }

    val motion = key(document.key, pages) { rememberExpandablePreviewMotion() }
    var selectedPath by rememberSaveable(document.key, pages) { mutableStateOf<String?>(null) }
    val selected = pages.firstOrNull { it.path == selectedPath }
    var selectedPainter by remember(document.key, pages) { mutableStateOf<AsyncImagePainter?>(null) }
    val painter = selected?.let { selectedPainter ?: rememberAsyncImagePainter(it.path) }
    val scroll = rememberScrollState()
    val previewActive = motion.expanded && selected != null

    AppModalBottomSheet(
        modifier = modifier,
        onDismissRequest = { if (!busy) onDismiss() },
        dismissOnBackPress = !previewActive && !busy,
    ) {
        FeatureModalBackHandler(
            enabled = previewActive,
            predictive = motion.predictive && LocalPredictiveBackGestureEnabled.current,
            onStarted = motion.onBackStarted,
            onProgress = motion.onBackProgress,
            onCancelled = motion.onBackCancelled,
            onCompleted = motion.close,
        )
        LocalNavigationBackHandler(
            enabled = previewActive && platformSdkInt() < 33,
            onBackCompleted = motion.close,
        )
        ShareImagePreviewContainer(
            progress = { motion.progress.value },
            expanded = previewActive,
            painter = painter,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = (LocalWindowSizeClass.current.heightDp.value * 0.85f).dp),
            compact = { imageModifier, viewportModifier ->
                Column(
                    Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AppText("${document.title}图片预览")
                    if (loading) AppText("正在加载完整内容并生成图片…")
                    if (pages.size > 1) AppText("内容较长，已分为 ${pages.size} 张图片，保存和分享均包含全部内容")
                    if (pages.isNotEmpty()) AppText("点击图片展开查看")
                    AppLazyColumn(
                        Modifier.fillMaxWidth().weight(1f, fill = false).then(viewportModifier),
                        userScrollEnabled = !previewActive,
                    ) {
                        itemsIndexed(pages, key = { _, page -> page.path }) { index, page ->
                            val thumbnailPainter = rememberAsyncImagePainter(page.path)
                            val ext = page.path.substringAfterLast('.', "")
                            val image = Modifier
                                .fillMaxWidth()
                                .aspectRatio(page.aspectRatio)
                                .platformExternalImagePathDragSource(
                                    filePath = page.path,
                                    label = document.title.ifBlank { "BiliPai" },
                                    previewTitle = document.title.ifBlank { "分享图片" },
                                    mimeType = if (ext.equals("jpg", ignoreCase = true) ||
                                        ext.equals("jpeg", ignoreCase = true)
                                    ) "image/jpeg" else "image/png",
                                    enabled = !busy && !previewActive,
                                )
                                .clickable(
                                    enabled = !busy && !previewActive,
                                    role = Role.Button,
                                    onClickLabel = "展开图片",
                                ) {
                                    selectedPainter = thumbnailPainter
                                    selectedPath = page.path
                                    scope.launch { scroll.scrollTo(0) }
                                    motion.open()
                                }
                                .then(if (page == selected) imageModifier else Modifier)
                            if (page == selected && painter != null) {
                                Image(painter, "分享图片 ${index + 1}", modifier = image)
                            } else {
                                Image(thumbnailPainter, "分享图片 ${index + 1}", modifier = image)
                            }
                        }
                    }
                    if (capturedPages.isEmpty()) Row(verticalAlignment = Alignment.CenterVertically) {
                        AppCheckbox(checked = footer, onCheckedChange = { if (!busy && !loading) footer = it })
                        AppText("显示二维码和署名页脚")
                    }
                    error?.let {
                        AppText(it)
                        AppTextButton(onClick = { retry++ }, enabled = !loading && !busy) { AppText("重新生成") }
                    }
                    status?.let { AppText(it) }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppTextButton(onClick = onDismiss, enabled = !busy, modifier = Modifier.weight(1f)) { AppText("关闭") }
                        AppButton(
                            onClick = {
                                scope.launch {
                                    try {
                                        val shared = shareRenderedSharePages(context, pages)
                                        if (!shared) error = "无法打开图片分享，请重试"
                                    } catch (_: Exception) {
                                        error = "无法打开图片分享，请重试"
                                    }
                                }
                            },
                            enabled = !loading && !busy && pages.isNotEmpty(),
                            modifier = Modifier.weight(1f),
                        ) { AppText("分享") }
                        AppButton(
                            onClick = { if (permission.isGranted) scope.launch { save() } else permission.request() },
                            enabled = !loading && !busy && pages.isNotEmpty(),
                            modifier = Modifier.weight(1f),
                        ) { AppText(if (busy) "保存中…" else "保存") }
                    }
                }
            },
            preview = { imageModifier, viewportModifier ->
                Column(Modifier.fillMaxSize().navigationBarsPadding().padding(16.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        AppText("图片 ${pages.indexOf(selected) + 1} / ${pages.size}", modifier = Modifier.weight(1f))
                        AppTextButton(onClick = motion.close, enabled = previewActive) { AppText("收起") }
                    }
                    Box(
                        Modifier.fillMaxWidth().weight(1f).clipToBounds().then(viewportModifier)
                            .verticalScroll(scroll, enabled = previewActive),
                    ) {
                        if (selected != null && painter != null) {
                            Image(
                                painter,
                                "分享图片 ${pages.indexOf(selected) + 1}，可上下滚动查看",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxWidth().aspectRatio(selected.aspectRatio).then(imageModifier),
                            )
                        }
                    }
                }
            },
        )
    }
}
