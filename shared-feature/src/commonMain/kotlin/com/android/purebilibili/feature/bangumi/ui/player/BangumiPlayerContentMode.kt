package com.android.purebilibili.feature.bangumi.ui.player

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.theme.resolveAdaptivePrimaryAccentColors
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppInteractionColors
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.components.AppButton
import com.android.purebilibili.core.ui.components.AppOutlinedTextField
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.ui.resolveFilledButtonContainerColor
import com.android.purebilibili.core.ui.resolveFilledButtonContentColor
import com.android.purebilibili.data.model.response.BangumiEpisode

/** 同一份番剧内容在普通页面、大屏分栏和全屏评论抽屉中的展示范围。 */
enum class BangumiPlayerContentMode {
    Tabs,
    Introduction,
    Comments,
    CommentOverlay,
}

/**
 * 可选择的集数卡片
 */
@Composable
fun EpisodeChipSelectable(
    episode: BangumiEpisode,
    isSelected: Boolean,
    isCourse: Boolean = false,
    onClick: () -> Unit
) {
    val selectedColors = AppInteractionColors.miuixContentSelection()
        ?: resolveAdaptivePrimaryAccentColors(MaterialTheme.colorScheme)

    if (isCourse) {
        AppSurface(
            modifier = Modifier
                .width(180.dp)
                .height(68.dp)
                .clickable(onClick = onClick),
            shape = AppShapes.container(ContainerLevel.Card),
            color = if (isSelected) {
                selectedColors.backgroundColor
            } else {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
            }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    AppText(
                        text = episode.title.ifEmpty { "第${episode.id}讲" },
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = if (isSelected) selectedColors.contentColor else AppContentColors.primaryText(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (episode.badge.isNotBlank()) {
                        Spacer(modifier = Modifier.width(4.dp))
                        BangumiEpisodeBadge(episode.badge)
                    }
                }
                if (episode.longTitle.isNotBlank()) {
                    AppText(
                        text = episode.longTitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isSelected) {
                            selectedColors.contentColor.copy(alpha = 0.8f)
                        } else {
                            AppContentColors.secondaryText()
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    } else {
        AppSurface(
            modifier = Modifier.clickable(onClick = onClick),
            shape = AppShapes.container(ContainerLevel.Chip),
            color = if (isSelected) selectedColors.backgroundColor else MaterialTheme.colorScheme.surfaceVariant
        ) {
            AppText(
                text = episode.title.ifEmpty { "第${episode.id}话" },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                color = if (isSelected) selectedColors.contentColor else AppContentColors.primaryText(),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
            )
        }
    }
}

/**
 * 快速跳转集数对话框
 */
@Composable
fun EpisodeJumpDialog(
    totalEpisodes: Int,
    onJump: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    var inputText by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    val submitJump: () -> Unit = {
        val epNumber = inputText.toIntOrNull()
        if (epNumber == null || epNumber < 1 || epNumber > totalEpisodes) {
            errorMessage = "请输入 1-$totalEpisodes 之间的数字"
        } else {
            onJump(epNumber)
        }
    }

    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { AppText("跳转到第几集") },
        text = {
            Column {
                AppOutlinedTextField(
                    value = inputText,
                    onValueChange = {
                        inputText = it.filter { char -> char.isDigit() }
                        errorMessage = null
                    },
                    label = { AppText("集数 (1-$totalEpisodes)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Go,
                    ),
                    keyboardActions = KeyboardActions(
                        onGo = { submitJump() },
                        onDone = { submitJump() },
                    ),
                    isError = errorMessage != null,
                    modifier = Modifier.fillMaxWidth()
                )
                if (errorMessage != null) {
                    AppText(
                        text = errorMessage!!,
                        color = AppContentColors.error(),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
        },
        confirmButton = {
            AppTextButton(onClick = submitJump) {
                AppText("跳转")
            }
        },
        dismissButton = {
            AppTextButton(onClick = onDismiss) {
                AppText("取消")
            }
        }
    )
}

/**
 * 错误内容显示
 */
@Composable
fun BangumiErrorContent(
    message: String,
    isVipRequired: Boolean,
    isLoginRequired: Boolean = false,
    canRetry: Boolean,
    onRetry: () -> Unit,
    onLogin: () -> Unit = {}
) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(32.dp)
        ) {
            AppText(
                text = when {
                    isVipRequired -> "👑"
                    isLoginRequired -> ""
                    else -> ""
                },
                style = MaterialTheme.typography.displaySmall
            )
            Spacer(modifier = Modifier.height(16.dp))
            AppText(
                text = message,
                style = MaterialTheme.typography.titleMedium,
                color = AppContentColors.primaryText(),
                textAlign = TextAlign.Center
            )
            if (isVipRequired) {
                Spacer(modifier = Modifier.height(8.dp))
                AppText(
                    text = "开通大会员即可观看",
                    style = MaterialTheme.typography.bodyMedium,
                    color = AppContentColors.accent()
                )
            }
            if (isLoginRequired) {
                Spacer(modifier = Modifier.height(24.dp))
                AppButton(
                    onClick = onLogin,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = resolveFilledButtonContainerColor(MaterialTheme.colorScheme),
                        contentColor = resolveFilledButtonContentColor(MaterialTheme.colorScheme)
                    )
                ) {
                    AppText("去登录")
                }
            }
            if (canRetry) {
                Spacer(modifier = Modifier.height(if (isLoginRequired) 12.dp else 24.dp))
                if (isLoginRequired) {
                    AppTextButton(onClick = onRetry) { AppText("重试") }
                } else {
                    AppButton(onClick = onRetry) { AppText("重试") }
                }
            }
        }
    }
}
