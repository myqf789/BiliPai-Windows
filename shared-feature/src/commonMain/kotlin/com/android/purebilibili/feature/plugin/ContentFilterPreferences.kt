package com.android.purebilibili.feature.plugin

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.core.platform.LocalPlatformContext
import com.android.purebilibili.core.store.ContentFilterRules
import com.android.purebilibili.core.store.ContentFilterScope
import com.android.purebilibili.core.store.ContentFilterSnapshot
import com.android.purebilibili.core.store.compileContentTitlePattern
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.components.AppPreference
import com.android.purebilibili.core.ui.components.AppSwitchPreference
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.ui.components.AppTextField
import com.android.purebilibili.feature.settings.SettingsIconRole
import com.android.purebilibili.feature.settings.rememberFeatureString
import com.android.purebilibili.feature.settings.rememberSettingsSemanticIcon
import kotlinx.coroutines.launch

@Composable
internal fun SharedContentFilterPreferences() {
    val context = LocalPlatformContext.current
    val scope = rememberCoroutineScope()
    val rules by remember(context) { ContentFilterRules.observeSettings(context) }
        .collectAsStateWithLifecycle<ContentFilterSnapshot?>(initialValue = null)
    var editing by rememberSaveable { mutableStateOf(false) }
    var text by rememberSaveable { mutableStateOf("") }
    var video by rememberSaveable { mutableStateOf(false) }
    var comment by rememberSaveable { mutableStateOf(true) }
    var danmaku by rememberSaveable { mutableStateOf(false) }
    var dynamic by rememberSaveable { mutableStateOf(false) }
    AppPreference(
        title = "共享屏蔽词",
        subtitle = "一处编辑，按所选范围应用；已有标题正则和弹幕规则继续生效",
        value = rules?.let { "${it.keywords.size} 个" } ?: "加载中",
        icon = rememberSettingsSemanticIcon(SettingsIconRole.COMMENT_BLOCKED_KEYWORDS),
        onClick = rules?.let { current ->
            {
                text = current.keywords.joinToString("\n")
                video = ContentFilterScope.VIDEO in current.scopes
                comment = ContentFilterScope.COMMENT in current.scopes
                danmaku = ContentFilterScope.DANMAKU in current.scopes
                dynamic = ContentFilterScope.DYNAMIC in current.scopes
                editing = true
            }
        },
    )
    LegacyContentKeywordEditors(rules)
    if (editing) AppAlertDialog(
        onDismissRequest = { editing = false },
        title = { AppText("共享屏蔽词") },
        text = {
            Column {
                AppText("每行一条规则（忽略大小写）：普通词包含即屏蔽；=词精准匹配；词1+词2同时包含才屏蔽；regex:支持正则。保存后立即更新已加载内容，关闭内容过滤插件后暂停。")
                AppTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = "屏蔽词",
                    singleLine = false,
                    minLines = 3,
                    maxLines = 5,
                )
                AppSwitchPreference(
                    title = "视频标题",
                    checked = video,
                    onCheckedChange = { video = it },
                    icon = rememberSettingsSemanticIcon(SettingsIconRole.PLAYBACK),
                )
                AppSwitchPreference(
                    title = "评论正文",
                    checked = comment,
                    onCheckedChange = { comment = it },
                    icon = rememberSettingsSemanticIcon(SettingsIconRole.INTERACTION_COMMENT),
                )
                AppSwitchPreference(
                    title = "弹幕内容",
                    checked = danmaku,
                    onCheckedChange = { danmaku = it },
                    icon = rememberSettingsSemanticIcon(SettingsIconRole.PIP_DANMAKU),
                )
                AppSwitchPreference(
                    title = "动态内容",
                    checked = dynamic,
                    onCheckedChange = { dynamic = it },
                    icon = rememberSettingsSemanticIcon(SettingsIconRole.DYNAMIC_PREVIEW_TEXT),
                )
            }
        },
        confirmButton = {
            AppTextButton(
                onClick = {
                    scope.launch {
                        ContentFilterRules.save(
                            context,
                            text,
                            buildSet {
                                if (video) add(ContentFilterScope.VIDEO)
                                if (comment) add(ContentFilterScope.COMMENT)
                                if (danmaku) add(ContentFilterScope.DANMAKU)
                                if (dynamic) add(ContentFilterScope.DYNAMIC)
                            },
                        )
                        editing = false
                    }
                },
                enabled = video || comment || danmaku || dynamic || text.isBlank(),
            ) { AppText("保存") }
        },
        dismissButton = { AppTextButton(onClick = { editing = false }) { AppText("取消") } },
    )
}

@Composable
internal fun RepeatedReplyFilterPreference() {
    val context = LocalPlatformContext.current
    val scope = rememberCoroutineScope()
    val rules by remember(context) { ContentFilterRules.observeSettings(context) }
        .collectAsStateWithLifecycle<ContentFilterSnapshot?>(initialValue = null)
    AppSwitchPreference(
        title = rememberFeatureString("repeated_reply_filter_title"),
        subtitle = rememberFeatureString("repeated_reply_filter_description"),
        checked = rules?.filterRepeatedReplies == true,
        enabled = rules != null,
        onCheckedChange = { enabled ->
            scope.launch { ContentFilterRules.saveRepeatedReplyFilter(context, enabled) }
        },
        icon = rememberSettingsSemanticIcon(SettingsIconRole.REPEATED_COMMENT_FILTER),
    )
}

@Composable
internal fun SharedBlockedUsersPreference() {
    val context = LocalPlatformContext.current
    val scope = rememberCoroutineScope()
    val users by remember(context) { observeBlockedUpSnapshotsBridge(context) }
        .collectAsStateWithLifecycle<List<BlockedUpSnapshotItem>?>(initialValue = null)
    var editing by rememberSaveable { mutableStateOf(false) }
    var text by rememberSaveable { mutableStateOf("") }
    val lines = remember(text) { text.lineSequence().map(String::trim).filter(String::isNotEmpty).toList() }
    val valid = lines.all { it.toLongOrNull()?.let { mid -> mid > 0L } == true }
    AppPreference(
        title = "用户黑名单",
        subtitle = "与本地黑名单共用，跨页面生效，不受插件开关影响",
        value = users?.let { "${it.size} 个" } ?: "加载中",
        icon = rememberSettingsSemanticIcon(SettingsIconRole.BLOCKED_LIST),
        onClick = users?.let { current ->
            {
                text = current.joinToString("\n") { it.mid.toString() }
                editing = true
            }
        },
    )
    if (editing) AppAlertDialog(
        onDismissRequest = { editing = false },
        title = { AppText("用户黑名单") },
        text = {
            Column {
                AppText("每行一个正整数 UID。此处编辑本地黑名单；已有用户的名称和头像会保留。")
                AppTextField(
                    value = text,
                    onValueChange = { text = it },
                    singleLine = false,
                    minLines = 3,
                    maxLines = 8,
                    isError = !valid,
                    supportingText = { if (!valid) AppText("请填写有效的正整数 UID") },
                )
            }
        },
        confirmButton = {
            AppTextButton(
                enabled = valid,
                onClick = {
                    scope.launch {
                        val wanted = lines.map(String::toLong).toSet()
                        replaceLocalBlockedUserIdsBridge(context, wanted)
                        editing = false
                    }
                },
            ) { AppText("保存") }
        },
        dismissButton = { AppTextButton(onClick = { editing = false }) { AppText("取消") } },
    )
}

@Composable
private fun LegacyContentKeywordEditors(rules: ContentFilterSnapshot?) {
    val context = LocalPlatformContext.current
    val scope = rememberCoroutineScope()
    var editor by rememberSaveable { mutableStateOf<String?>(null) }
    var text by rememberSaveable { mutableStateOf("") }
    val regexError = remember(text, editor) {
        if (editor != "video") null else try {
            compileContentTitlePattern(text)
            null
        } catch (_: IllegalArgumentException) { "正则表达式无效，请修改后保存" }
    }
    AppTextButton(enabled = rules != null, onClick = {
        text = rules!!.videoTitlePattern
        editor = "video"
    }) { AppText("视频标题正则") }
    AppTextButton(enabled = rules != null, onClick = {
        text = rules!!.adVideoKeywords.joinToString("\n")
        editor = "ad"
    }) { AppText("去广告增强的标题屏蔽词") }
    AppTextButton(enabled = rules != null, onClick = {
        text = rules!!.legacyDanmakuKeywords.joinToString("\n")
        editor = "danmaku"
    }) { AppText("弹幕增强的屏蔽词") }
    if (editor != null) AppAlertDialog(
        onDismissRequest = { editor = null },
        title = {
            AppText(
                when (editor) {
                    "video" -> "视频标题正则"
                    "danmaku" -> "弹幕增强的屏蔽词"
                    else -> "标题屏蔽词"
                }
            )
        },
        text = {
            Column {
                AppText(
                    when (editor) {
                        "video" -> "保留原有标题正则规则，仅过滤视频，随内容过滤插件启停。每行一条。"
                        "danmaku" -> "保留原有弹幕普通文本规则，随弹幕增强插件及其过滤开关启停。每行一个关键词。"
                        else -> "保留原有普通文本规则，仅过滤视频，随去广告增强插件启停。每行一个关键词。"
                    }
                )
                AppTextField(
                    value = text,
                    onValueChange = { text = it },
                    singleLine = false,
                    minLines = 3,
                    maxLines = 8,
                    isError = regexError != null,
                    supportingText = { regexError?.let { AppText(it) } },
                )
            }
        },
        confirmButton = {
            AppTextButton(
                enabled = regexError == null,
                onClick = {
                    scope.launch {
                        when (editor) {
                            "video" -> ContentFilterRules.saveVideoPattern(context, text)
                            "danmaku" -> ContentFilterRules.saveDanmakuKeywords(context, text)
                            else -> ContentFilterRules.saveAdKeywords(context, text)
                        }
                        editor = null
                    }
                },
            ) { AppText("保存") }
        },
        dismissButton = { AppTextButton(onClick = { editor = null }) { AppText("取消") } },
    )
}
