// 文件路径: core/plugin/PluginStore.kt
package com.android.purebilibili.core.plugin

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.android.purebilibili.core.platform.AppPreferencesStoreFactory
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.store.SettingsManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json

private fun PlatformContext.pluginDataStore() =
    AppPreferencesStoreFactory.get(this, "plugin_prefs")

/**
 * 🗄️ 插件配置持久化存储
 *
 * 使用 DataStore 存储每个插件的启用状态和配置
 */
object PluginStore {

    private val effectMatchHintsEnabledKey = booleanPreferencesKey("effect_match_hints_enabled")

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    /**
     * 获取插件启用状态 (Flow)
     */
    fun isEnabledFlow(context: PlatformContext, pluginId: String): Flow<Boolean> {
        if (pluginId == BuiltinPluginIds.SPONSOR_BLOCK) {
            return SettingsManager.getSponsorBlockEnabled(context)
        }
        val key = booleanPreferencesKey("plugin_enabled_$pluginId")
        return context.pluginDataStore().data.map { prefs ->
            prefs[key] ?: resolvePluginDefaultEnabled(pluginId)
        }
    }

    /**
     * 获取插件启用状态 (同步)
     */
    suspend fun isEnabled(context: PlatformContext, pluginId: String): Boolean {
        return isEnabledFlow(context, pluginId).first()
    }

    /**
     * 设置插件启用状态
     */
    suspend fun setEnabled(context: PlatformContext, pluginId: String, enabled: Boolean) {
        if (pluginId == BuiltinPluginIds.SPONSOR_BLOCK) {
            SettingsManager.persistSponsorBlockEnabled(context, enabled)
            return
        }
        val key = booleanPreferencesKey("plugin_enabled_$pluginId")
        context.pluginDataStore().edit { prefs ->
            prefs[key] = enabled
        }
    }

    /** 是否显示去广告、弹幕过滤等高频命中提示。 */
    fun effectMatchHintsEnabledFlow(context: PlatformContext): Flow<Boolean> {
        return context.pluginDataStore().data.map { prefs ->
            prefs[effectMatchHintsEnabledKey] ?: false
        }
    }

    suspend fun setEffectMatchHintsEnabled(context: PlatformContext, enabled: Boolean) {
        context.pluginDataStore().edit { prefs ->
            prefs[effectMatchHintsEnabledKey] = enabled
        }
    }

    /**
     * 获取插件配置 (JSON 字符串)
     */
    suspend fun getConfigJson(context: PlatformContext, pluginId: String): String? {
        val key = stringPreferencesKey("plugin_config_$pluginId")
        return context.pluginDataStore().data.map { prefs ->
            prefs[key]
        }.first()
    }

    /**
     * 获取插件配置 (JSON 字符串, Flow)
     */
    fun getConfigJsonFlow(context: PlatformContext, pluginId: String): Flow<String?> {
        val key = stringPreferencesKey("plugin_config_$pluginId")
        return context.pluginDataStore().data.map { prefs ->
            prefs[key]
        }
    }

    /**
     * 设置插件配置 (JSON 字符串)
     */
    suspend fun setConfigJson(context: PlatformContext, pluginId: String, configJson: String) {
        val key = stringPreferencesKey("plugin_config_$pluginId")
        context.pluginDataStore().edit { prefs ->
            prefs[key] = configJson
        }
    }

    /**
     * 获取插件私有数据 (JSON 字符串)
     */
    suspend fun getDataJson(context: PlatformContext, pluginId: String, name: String): String? {
        val key = stringPreferencesKey("plugin_data_${pluginId}_$name")
        return context.pluginDataStore().data.map { prefs ->
            prefs[key]
        }.first()
    }

    /**
     * 设置插件私有数据 (JSON 字符串)
     */
    suspend fun setDataJson(context: PlatformContext, pluginId: String, name: String, dataJson: String) {
        val key = stringPreferencesKey("plugin_data_${pluginId}_$name")
        context.pluginDataStore().edit { prefs ->
            prefs[key] = dataJson
        }
    }
}
