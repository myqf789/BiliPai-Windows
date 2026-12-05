package com.android.purebilibili.feature.dynamic.components

import androidx.compose.runtime.Composable
import com.android.purebilibili.data.model.response.DynamicItem
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

fun buildDynamicShareCardContent(item: DynamicItem): String {
    val title = item.modules.module_dynamic?.major?.opus?.title.orEmpty()
    val body = item.modules.module_dynamic?.desc?.text
        .orEmpty()
        .ifBlank { item.modules.module_dynamic?.major?.opus?.summary?.text.orEmpty() }
        .take(120)
    val author = item.modules.module_author
    val isDynamic = item.basic?.comment_type == 17
    val sourceId = if (isDynamic) item.id_str else item.basic?.rid_str.orEmpty().ifBlank { item.id_str }
    val thumb = if (isDynamic) {
        author?.face.orEmpty()
    } else {
        item.modules.module_dynamic?.major?.opus?.pics?.firstOrNull()?.url.orEmpty()
    }
    return buildJsonObject {
        put("id", sourceId)
        put("title", title.ifBlank { body })
        put("headline", "")
        put("source", if (isDynamic) 11 else 2)
        if (thumb.isNotBlank()) put("thumb", thumb)
        put("author", author?.name.orEmpty())
        put("author_id", author?.mid?.toString().orEmpty())
    }.toString()
}

@Composable
expect fun DynamicShareToMessageDialog(
    item: DynamicItem,
    onDismiss: () -> Unit,
    onResult: (Boolean, String) -> Unit,
)
