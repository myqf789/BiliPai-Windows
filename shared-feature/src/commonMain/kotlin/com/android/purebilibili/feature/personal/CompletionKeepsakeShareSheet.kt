package com.android.purebilibili.feature.personal

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.platform.LocalPlatformContext
import com.android.purebilibili.core.platform.PlatformToastBridge
import com.android.purebilibili.core.ui.AdaptiveLoadingIndicator
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppHapticScene
import com.android.purebilibili.core.ui.AppModalBottomSheet
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.components.AppButton
import com.android.purebilibili.core.ui.components.AppFilterChip
import com.android.purebilibili.core.ui.components.AppOutlinedButton
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.appVerticalScroll
import com.android.purebilibili.core.ui.isAppInDarkTheme
import com.android.purebilibili.core.ui.rememberAppHapticFeedback
import com.android.purebilibili.core.util.LocalWindowSizeClass
import com.android.purebilibili.feature.common.rememberFeatureStoragePermissionState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CompletionKeepsakeShareSheet(
    record: CompletionKeepsakeRecord,
    onDismiss: () -> Unit,
) {
    val context = LocalPlatformContext.current
    val scope = rememberCoroutineScope()
    val haptics = rememberAppHapticFeedback(AppHapticScene.RESULTS)
    val payload = remember(record) { buildCompletionKeepsakeCardPayload(record) }
    val initialTheme = if (isAppInDarkTheme()) CompletionKeepsakeCardTheme.NIGHT_FILM else CompletionKeepsakeCardTheme.WARM_PAPER
    var selectedTheme by remember(record.id) { mutableStateOf(initialTheme) }
    var previewCard by remember(record.id) { mutableStateOf<RenderedKeepsakeCard?>(null) }
    var rendering by remember(record.id) { mutableStateOf(true) }
    var busy by remember(record.id) { mutableStateOf(false) }

    DisposableEffect(record.id) {
        onDispose {
            releaseRenderedKeepsakeCard(previewCard)
            previewCard = null
        }
    }

    LaunchedEffect(payload, selectedTheme) {
        rendering = true
        val rendered = renderCompletionKeepsakeCard(context, payload, selectedTheme)
        val previous = previewCard
        previewCard = rendered
        if (previous != null && previous !== rendered) releaseRenderedKeepsakeCard(previous)
        rendering = false
    }

    suspend fun saveCard() {
        val current = previewCard ?: return
        if (busy) return
        busy = true
        try {
            val saved = saveCompletionKeepsakeCardToGallery(context, current)
            if (saved) {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                PlatformToastBridge.show(context, "完结纪念卡已保存")
            } else {
                PlatformToastBridge.show(context, "保存失败，请稍后重试")
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } finally {
            busy = false
        }
    }

    val storagePermission = rememberFeatureStoragePermissionState { granted ->
        if (granted) scope.launch { saveCard() }
    }
    val maxHeight = (LocalWindowSizeClass.current.heightDp.value * 0.86f).dp

    AppModalBottomSheet(
        onDismissRequest = { if (!busy) onDismiss() },
        dismissOnBackPress = !busy,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = maxHeight)
                .navigationBarsPadding()
                .appVerticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AppText(
                text = "完结纪念卡片",
                style = MaterialTheme.typography.titleMedium,
                color = AppContentColors.primaryText(),
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 200.dp, max = 380.dp)
                    .clip(AppShapes.container(ContainerLevel.Card)),
                contentAlignment = Alignment.Center,
            ) {
                val card = previewCard
                if (card != null) {
                    val bmp = card.previewImage
                    Image(
                        bitmap = bmp,
                        contentDescription = "完结纪念卡片预览",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(
                                (bmp.width.toFloat() / bmp.height.coerceAtLeast(1).toFloat())
                                    .coerceIn(0.6f, 1.8f),
                            ),
                    )
                }
                if (rendering) AdaptiveLoadingIndicator(size = 24.dp)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CompletionKeepsakeCardTheme.entries.forEach { theme ->
                    AppFilterChip(
                        selected = selectedTheme == theme,
                        onClick = { selectedTheme = theme },
                        label = { AppText(theme.label) },
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                AppOutlinedButton(
                    enabled = !busy && previewCard != null,
                    onClick = {
                        val current = previewCard ?: return@AppOutlinedButton
                        scope.launch {
                            busy = true
                            try {
                                val ok = shareCompletionKeepsakeCard(context, current)
                                if (!ok) {
                                    PlatformToastBridge.show(context, "生成分享图片失败")
                                }
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (_: Exception) {
                                PlatformToastBridge.show(context, "无法打开分享，请稍后重试")
                            } finally {
                                busy = false
                            }
                        }
                    },
                    modifier = Modifier.weight(1f),
                ) { AppText("分享") }
                AppButton(
                    enabled = !busy && previewCard != null,
                    onClick = {
                        if (storagePermission.isGranted) scope.launch { saveCard() }
                        else storagePermission.request()
                    },
                    modifier = Modifier.weight(1f),
                ) { AppText(if (busy) "处理中…" else "保存相册") }
            }
        }
    }
}
