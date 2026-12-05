package com.android.purebilibili.feature.search

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.platform.LocalPlatformContext
import com.android.purebilibili.core.platform.PlatformFilePicker
import com.android.purebilibili.core.platform.PlatformToastBridge
import com.android.purebilibili.core.platform.SaveFileRequest
import com.android.purebilibili.core.platform.currentEpochMillis
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppDialogAction
import com.android.purebilibili.core.ui.common.copyPlainTextToClipboard
import com.android.purebilibili.core.ui.components.AppHorizontalDivider
import com.android.purebilibili.core.ui.components.AppOutlinedTextField
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.appActionClickable
import com.android.purebilibili.core.ui.components.appVerticalScroll as verticalScroll
import com.android.purebilibili.core.platform.PlatformLog
import com.android.purebilibili.feature.common.featureString
import com.android.purebilibili.feature.common.readPlainTextFromClipboard
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray

private val searchHistoryJson = Json { prettyPrint = true }

internal fun encodeSearchHistory(keywords: List<String>): String =
    searchHistoryJson.encodeToString(keywords.map { it.trim() }.filter { it.isNotEmpty() }.distinct())

internal fun decodeSearchHistory(raw: String): List<String> {
    val array = searchHistoryJson.parseToJsonElement(raw).let { it as? JsonArray }?.jsonArray
        ?: throw IllegalArgumentException("Expected a JSON array")
    return array.map { value ->
        require(value is JsonPrimitive && value.isString && value.content.isNotBlank())
        value.content
    }.distinct()
}

@Composable
internal fun rememberSearchHistoryTransfer(viewModel: SearchViewModel): () -> Unit {
    val context = LocalPlatformContext.current
    val scope = rememberCoroutineScope()
    var showMenu by remember { mutableStateOf(false) }
    var input by remember { mutableStateOf<String?>(null) }
    var inputInvalid by remember { mutableStateOf(false) }
    var pendingImport by remember { mutableStateOf<List<String>?>(null) }
    var busy by remember { mutableStateOf(false) }

    fun notify(key: String, fallback: String) =
        PlatformToastBridge.show(context, featureString(context, key, fallback))

    fun runTransfer(failureKey: String, failureFallback: String, action: suspend () -> Unit) {
        if (busy) return
        busy = true
        scope.launch {
            try {
                action()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                PlatformLog.e("SearchHistoryTransfer", "Search history operation failed", e)
                notify(failureKey, failureFallback)
            } finally {
                busy = false
            }
        }
    }

    suspend fun prepareImport(text: String): Boolean {
        val keywords = withContext(Dispatchers.Default) {
            try {
                decodeSearchHistory(text.removePrefix("\uFEFF"))
            } catch (_: IllegalArgumentException) {
                null
            }
        } ?: return false
        pendingImport = keywords
        return true
    }

    if (showMenu) {
        AppAlertDialog(
            onDismissRequest = { showMenu = false },
            title = { AppText(featureString("search_history_transfer", "导出 / 导入搜索记录")) },
            text = {
                Column(
                    Modifier
                        .heightIn(max = 300.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    SearchHistoryTransferOption(featureString("search_history_copy", "复制搜索记录 JSON")) {
                        showMenu = false
                        runTransfer("search_history_export_failed", "导出搜索记录失败") {
                            copyPlainTextToClipboard(context, viewModel.exportHistory())
                            notify("search_history_copied", "已复制搜索记录")
                        }
                    }
                    SearchHistoryTransferOption(featureString("search_history_save", "导出为 JSON 文件")) {
                        showMenu = false
                        runTransfer("search_history_export_failed", "导出搜索记录失败") {
                            val json = viewModel.exportHistory()
                            val targetPath = PlatformFilePicker.pickSaveTarget(
                                SaveFileRequest(
                                    suggestedName = "bilipai_search_${currentEpochMillis()}.json",
                                    mimeType = "application/json",
                                    allowedExtensions = listOf("json"),
                                ),
                            ) ?: return@runTransfer
                            withContext(Dispatchers.IO) {
                                java.io.File(targetPath).apply { parentFile?.mkdirs() }
                                    .writeText(json, Charsets.UTF_8)
                            }
                            notify("search_history_exported", "已导出搜索记录")
                        }
                    }
                    AppHorizontalDivider()
                    SearchHistoryTransferOption(featureString("search_history_input", "手动输入 JSON 导入")) {
                        showMenu = false
                        inputInvalid = false
                        input = ""
                    }
                    SearchHistoryTransferOption(featureString("search_history_paste", "从剪贴板导入")) {
                        showMenu = false
                        runTransfer("search_history_import_failed", "导入搜索记录失败") {
                            val text = readPlainTextFromClipboard(context)
                            when {
                                text.isNullOrBlank() -> notify("search_history_clipboard_empty", "剪贴板为空")
                                !prepareImport(text) -> notify("search_history_invalid", "搜索记录 JSON 格式无效")
                                else -> Unit
                            }
                        }
                    }
                    SearchHistoryTransferOption(featureString("search_history_open", "从文件导入")) {
                        showMenu = false
                        runTransfer("search_history_import_failed", "导入搜索记录失败") {
                            val picked = PlatformFilePicker.pickOpenFile(
                                mimeTypes = listOf("application/json", "text/plain", "*/*"),
                            ) ?: return@runTransfer
                            val text = withContext(Dispatchers.IO) {
                                picked.source.readBytes()?.decodeToString()
                            } ?: throw IllegalStateException("Unable to open source")
                            if (!prepareImport(text)) notify("search_history_invalid", "搜索记录 JSON 格式无效")
                        }
                    }
                }
            },
        )
    }

    input?.let { draft ->
        AppAlertDialog(
            onDismissRequest = { if (!busy) input = null },
            title = { AppText(featureString("search_history_input_title", "粘贴搜索记录 JSON")) },
            text = {
                AppOutlinedTextField(
                    value = draft,
                    onValueChange = {
                        input = it
                        inputInvalid = false
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !busy,
                    labelText = featureString("search_history_json", "搜索记录 JSON"),
                    minLines = 3,
                    maxLines = 6,
                    isError = inputInvalid,
                    supportingText = if (inputInvalid) {
                        { AppText(featureString("search_history_invalid", "搜索记录 JSON 格式无效")) }
                    } else null,
                )
            },
            confirmButton = {
                AppDialogAction(onClick = {
                    runTransfer("search_history_import_failed", "导入搜索记录失败") {
                        if (prepareImport(draft)) input = null else inputInvalid = true
                    }
                }) { AppText(featureString("search_history_preview", "预览导入")) }
            },
            dismissButton = {
                AppDialogAction(onClick = { if (!busy) input = null }) {
                    AppText(featureString("common_cancel", "取消"))
                }
            },
        )
    }

    pendingImport?.let { keywords ->
        AppAlertDialog(
            onDismissRequest = { if (!busy) pendingImport = null },
            title = { AppText(featureString("search_history_import_title", "导入搜索记录")) },
            text = {
                Column(
                    Modifier
                        .heightIn(max = 220.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    AppText(featureString("search_history_replace", "将使用以下 ${keywords.size} 条记录替换当前搜索历史：", keywords.size))
                    keywords.take(8).forEach { keyword ->
                        AppText(
                            text = keyword,
                            modifier = Modifier.padding(top = 6.dp),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (keywords.size > 8) AppText("…")
                }
            },
            confirmButton = {
                AppDialogAction(onClick = {
                    runTransfer("search_history_import_failed", "导入搜索记录失败") {
                        viewModel.replaceHistory(keywords)
                        pendingImport = null
                        notify("search_history_imported", "已导入搜索记录")
                    }
                }) { AppText(featureString("search_history_import_confirm", "确认导入")) }
            },
            dismissButton = {
                AppDialogAction(onClick = { if (!busy) pendingImport = null }) {
                    AppText(featureString("common_cancel", "取消"))
                }
            },
        )
    }
    return { if (!busy) showMenu = true }
}

@Composable
private fun SearchHistoryTransferOption(
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    AppText(
        text = label,
        modifier = modifier
            .fillMaxWidth()
            .appActionClickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(horizontal = 8.dp, vertical = 14.dp),
    )
}
