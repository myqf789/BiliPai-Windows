package com.android.purebilibili.feature.live

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.platform.LocalPlatformContext
import com.android.purebilibili.core.platform.PlatformToastBridge
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.components.AppDropdownMenuItem
import com.android.purebilibili.core.ui.components.AppGlassMenu
import com.android.purebilibili.core.ui.components.AppGlassMenuSource
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.ui.components.appVerticalScroll as verticalScroll
import com.android.purebilibili.core.util.toUserFriendlyMessage
import com.android.purebilibili.data.model.response.LiveFeedbackReason
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LiveFeedbackDialog(
    card: LiveRoomCardUiModel,
    onSubmit: suspend (LiveFeedbackReason) -> Result<Unit>,
    onDismiss: () -> Unit,
    source: AppGlassMenuSource? = null,
) {
    val context = LocalPlatformContext.current
    val scope = rememberCoroutineScope()
    var submitting by remember(card.roomId) { mutableStateOf(false) }
    fun submit(reason: LiveFeedbackReason) {
        if (submitting) return
        submitting = true
        scope.launch {
            try {
                onSubmit(reason).onSuccess {
                    PlatformToastBridge.show(context, "提交成功", isLong = false)
                    onDismiss()
                }.onFailure {
                    PlatformToastBridge.show(context, it.toUserFriendlyMessage("提交失败，请重试"), isLong = false)
                }
            } finally {
                submitting = false
            }
        }
    }
    if (AppGlassMenu(
            expanded = true,
            onDismissRequest = { if (!submitting) onDismiss() },
            title = "推荐反馈",
            source = source,
            maxHeight = 400.dp,
        ) {
            Column {
                card.feedback.forEach { group ->
                    AppText(group.title, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
                    if (group.subtitle.isNotBlank()) {
                        AppText(
                            group.subtitle,
                            color = AppContentColors.secondaryText(),
                            modifier = Modifier.padding(horizontal = 12.dp),
                        )
                    }
                    group.reasons.filter { it.name.isNotBlank() && it.idType.isNotBlank() }.forEach { reason ->
                        AppDropdownMenuItem(
                            text = { AppText(reason.name) },
                            enabled = !submitting,
                            dismissOnClick = false,
                            onClick = { submit(reason) },
                        )
                    }
                }
                if (submitting) AppText("正在提交…", modifier = Modifier.padding(12.dp))
            }
        }
    ) return
    AppAlertDialog(
        onDismissRequest = { if (!submitting) onDismiss() },
        title = { AppText("推荐反馈") },
        text = {
            Column(Modifier.heightIn(max = 400.dp).verticalScroll(rememberScrollState())) {
                card.feedback.forEach { group ->
                    AppText(group.title)
                    if (group.subtitle.isNotBlank()) AppText(group.subtitle, color = AppContentColors.secondaryText())
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        group.reasons.filter { it.name.isNotBlank() && it.idType.isNotBlank() }.forEach { reason ->
                            AppTextButton(enabled = !submitting, onClick = { submit(reason) }) {
                                AppText(reason.name)
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
                if (submitting) AppText("正在提交…", color = AppContentColors.secondaryText())
            }
        },
        confirmButton = { AppTextButton(enabled = !submitting, onClick = onDismiss) { AppText("取消") } },
    )
}
