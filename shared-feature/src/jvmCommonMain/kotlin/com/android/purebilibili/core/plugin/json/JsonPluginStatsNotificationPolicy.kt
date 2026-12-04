package com.android.purebilibili.core.plugin.json

import com.android.purebilibili.core.platform.KeyValueStoreFactory
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.appScopeContext
import com.android.purebilibili.core.platform.edit
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private const val JSON_PLUGIN_STATS_NOTIFICATION_PREFS = "json_plugin_stats_notification"
private const val KEY_ENABLED = "enabled"
private const val KEY_LAST_SUMMARY_JSON = "last_summary_json"
private const val KEY_LAST_SUMMARY_PREFIX = "last_summary_"
private const val MAX_PLUGIN_NAMES_IN_BODY = 3

private val policyJson = Json { ignoreUnknownKeys = true }

data class JsonPluginStatsNotificationConfig(
    val enabled: Boolean = false
)

data class JsonPluginStatsSummaryNotification(
    val title: String,
    val body: String,
    val nextSummaryStats: Map<String, Int>
)

fun buildJsonPluginStatsSummaryNotification(
    config: JsonPluginStatsNotificationConfig,
    plugins: List<LoadedJsonPlugin>,
    currentStats: Map<String, Int>,
    lastSummaryStats: Map<String, Int>
): JsonPluginStatsSummaryNotification? {
    if (!config.enabled) return null
    val pluginNames = plugins.associate { it.plugin.id to it.plugin.name }
    val deltas = currentStats
        .mapNotNull { (pluginId, currentCount) ->
            val delta = currentCount - lastSummaryStats.getOrDefault(pluginId, 0)
            if (delta > 0) pluginId to delta else null
        }
        .sortedWith(compareByDescending<Pair<String, Int>> { it.second }.thenBy { pluginNames[it.first] ?: it.first })
    if (deltas.isEmpty()) return null

    val total = deltas.sumOf { it.second }
    val detail = deltas
        .take(MAX_PLUGIN_NAMES_IN_BODY)
        .joinToString("、") { (pluginId, delta) ->
            "${pluginNames[pluginId] ?: pluginId} $delta"
        }
    val suffix = if (deltas.size > MAX_PLUGIN_NAMES_IN_BODY) {
        " 等 ${deltas.size} 个插件"
    } else {
        ""
    }
    return JsonPluginStatsSummaryNotification(
        title = "插件统计汇总",
        body = "上次汇总后已过滤 $total 项：$detail$suffix",
        nextSummaryStats = currentStats
    )
}

fun buildJsonPluginStatsTestNotification(): JsonPluginStatsSummaryNotification {
    return JsonPluginStatsSummaryNotification(
        title = "插件统计测试通知",
        body = "通知权限正常后，这里会汇总 JSON 规则插件过滤数量",
        nextSummaryStats = emptyMap()
    )
}

fun readJsonPluginStatsNotificationConfig(context: PlatformContext): JsonPluginStatsNotificationConfig {
    val prefs = KeyValueStoreFactory.open(
        context.appScopeContext(),
        JSON_PLUGIN_STATS_NOTIFICATION_PREFS,
    )
    return JsonPluginStatsNotificationConfig(
        enabled = prefs.getBoolean(KEY_ENABLED, false)
    )
}

fun persistJsonPluginStatsNotificationConfig(
    context: PlatformContext,
    config: JsonPluginStatsNotificationConfig
) {
    KeyValueStoreFactory.open(
        context.appScopeContext(),
        JSON_PLUGIN_STATS_NOTIFICATION_PREFS,
    ).edit {
        putBoolean(KEY_ENABLED, config.enabled)
    }
}

fun readLastJsonPluginStatsSummary(context: PlatformContext): Map<String, Int> {
    val prefs = KeyValueStoreFactory.open(
        context.appScopeContext(),
        JSON_PLUGIN_STATS_NOTIFICATION_PREFS,
    )
    val raw = prefs.getString(KEY_LAST_SUMMARY_JSON, null)
    val decoded = if (!raw.isNullOrBlank()) {
        runCatching { policyJson.decodeFromString<Map<String, Int>>(raw) }.getOrNull().orEmpty()
    } else {
        emptyMap()
    }
    if (decoded.isNotEmpty()) return decoded
    val fallback = mutableMapOf<String, Int>()
    JsonPluginManager.plugins.value.forEach { loaded ->
        val key = "$KEY_LAST_SUMMARY_PREFIX${loaded.plugin.id}"
        if (prefs.contains(key)) {
            fallback[loaded.plugin.id] = prefs.getInt(key, 0)
        }
    }
    return fallback
}

fun persistLastJsonPluginStatsSummary(
    context: PlatformContext,
    stats: Map<String, Int>
) {
    val prefs = KeyValueStoreFactory.open(
        context.appScopeContext(),
        JSON_PLUGIN_STATS_NOTIFICATION_PREFS,
    )
    prefs.edit {
        putString(KEY_LAST_SUMMARY_JSON, policyJson.encodeToString(stats))
        stats.forEach { (pluginId, count) ->
            putInt("$KEY_LAST_SUMMARY_PREFIX$pluginId", count)
        }
    }
}
