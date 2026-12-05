package com.android.purebilibili.feature.login

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

internal class GeetestConfigRejectedException(reason: String) :
    IllegalStateException("极验配置服务拒绝请求: $reason")

internal fun parseGeetestConfig(raw: String, gt: String, challenge: String): String {
    val payload = raw.trim().removePrefix("(").removeSuffix(")")
    val root = Json.parseToJsonElement(payload).jsonObject
    val status = root["status"]?.jsonPrimitive?.contentOrNull.orEmpty()
    if (status != "success") {
        // 配置服务拒绝与 JSON 解析失败分开描述，不输出完整响应及验证会话参数。
        val reason = root["error"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
            ?: root["message"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
            ?: status.ifBlank { "缺少状态" }
        throw GeetestConfigRejectedException(reason)
    }
    val data = root["data"]?.jsonObject ?: error("极验配置缺少 data")
    return buildJsonObject {
        data.forEach { (key, value) -> put(key, value) }
        put("gt", gt)
        put("challenge", challenge)
        put("offline", false)
        put("new_captcha", true)
        put("product", "bind")
        put("width", "100%")
        put("https", true)
        put("protocol", "https://")
    }.toString()
}
