package com.android.purebilibili.feature.plugin

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.core.platform.LocalPlatformContext
import com.android.purebilibili.core.store.ContentFilterRules
import com.android.purebilibili.core.store.ContentFilterScope
import com.android.purebilibili.core.store.ContentFilterSnapshot
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.components.AppOutlinedTextField
import com.android.purebilibili.core.ui.components.AppPreference
import com.android.purebilibili.core.ui.components.AppSwitchPreference
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.feature.settings.SettingsIconRole
import com.android.purebilibili.feature.settings.rememberFeatureString
import com.android.purebilibili.feature.settings.rememberSettingsSemanticIcon
import kotlinx.coroutines.launch

@Composable
fun ContentPatternListSection(
    scope: ContentFilterScope,
    emptyText: String,
    dialogTitle: String,
    inputLabel: String,
    inputPlaceholder: String,
) {
    val context = LocalPlatformContext.current
    val snapshot by ContentFilterRules.current.collectAsStateWithLifecycle()
    val patterns = when (scope) {
        ContentFilterScope.VIDEO_TITLE -> snapshot.videoTitlePatterns
        ContentFilterScope.COMMENT_CONTENT -> snapshot.commentPatterns
        ContentFilterScope.DANMAKU -> snapshot.danmakuPatterns
    }
    val coroutineScope = rememberCoroutineScope()
    var showAdd by remember { mutableStateOf(false) }

    AppPreference(
        title = dialogTitle,
        subtitle = if (patterns.isEmpty()) emptyText else "${patterns.size} 条：${patterns.take(3).joinToString("、")}",
        icon = rememberSettingsSemanticIcon(SettingsIconRole.COMMENT_BLOCKED_KEYWORDS),
        onClick = { showAdd = true },
    )

    if (showAdd) {
        var input by remember { mutableStateOf("") }
        var isRegex by remember { mutableStateOf(false) }
        val error = remember(input, isRegex) {
            if (isRegex && input.isNotBlank()) runCatching { Regex(input) }.exceptionOrNull()?.message else null
        }
        AppAlertDialog(
            onDismissRequest = { showAdd = false },
            title = { AppText(dialogTitle) },
            text = {
                Column {
                    AppOutlinedTextField(
                        value = input,
                        onValueChange = { input = it },
                        label = { AppText(inputLabel) },
                        placeholder = { AppText(inputPlaceholder) },
                        isError = error != null,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (error != null) {
                        Spacer(Modifier.height(4.dp))
                        AppText(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                    Spacer(Modifier.height(8.dp))
                    AppSwitchPreference(
                        title = "正则表达式匹配",
                        checked = isRegex,
                        onCheckedChange = { isRegex = it },
                    )
                    patterns.forEach { entry ->
                        AppPreference(
                            title = entry,
                            subtitle = "点击移除",
                            onClick = { coroutineScope.launch { ContentFilterRules.removePattern(context, scope, entry) } },
                        )
                    }
                }
            },
            confirmButton = {
                AppTextButton(
                    enabled = input.isNotBlank() && error == null,
                    onClick = {
                        coroutineScope.launch {
                            ContentFilterRules.addPattern(context, scope, input.trim(), isRegex)
                            input = ""
                        }
                    },
                ) { AppText("添加") }
            },
            dismissButton = {
                AppTextButton(onClick = { showAdd = false }) { AppText("关闭") }
            },
        )
    }
}

@Composable
fun RepeatedReplyFilterPreference() {
    val context = LocalPlatformContext.current
    val snapshot by ContentFilterRules.current.collectAsStateWithLifecycle()
    val coroutineScope = rememberCoroutineScope()
    AppSwitchPreference(
        title = rememberFeatureString("repeated_reply_filter_title"),
        subtitle = rememberFeatureString("repeated_reply_filter_description"),
        checked = snapshot.collapseRepeatedReplies,
        onCheckedChange = { checked ->
            coroutineScope.launch { ContentFilterRules.setCollapseRepeatedReplies(context, checked) }
        },
        icon = rememberSettingsSemanticIcon(SettingsIconRole.REPEATED_COMMENT_FILTER),
    )
}

@Composable
fun BlockedUpsSection() {
    val context = LocalPlatformContext.current
    val repository = remember(context) { com.android.purebilibili.data.repository.BlockedUpRepository.getInstance(context) }
    val blockedUps by remember(repository) { repository.getAllBlockedUps() }
        .collectAsStateWithLifecycle(initialValue = null)
    val coroutineScope = rememberCoroutineScope()

    blockedUps.orEmpty().forEach { up ->
        AppPreference(
            title = up.name.ifBlank { "UP主 (${up.mid})" },
            subtitle = "UID: ${up.mid} · 点击取消屏蔽",
            icon = rememberSettingsSemanticIcon(SettingsIconRole.BLOCKED_LIST),
            onClick = {
                coroutineScope.launch { repository.unblockUp(up.mid) }
            },
        )
    }
}
