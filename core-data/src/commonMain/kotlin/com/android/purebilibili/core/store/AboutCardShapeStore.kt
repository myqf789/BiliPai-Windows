package com.android.purebilibili.core.store
import com.android.purebilibili.core.platform.AppPreferencesStoreFactory

import com.android.purebilibili.core.platform.PlatformContext
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

data class AboutCardShapeSettings(
    val topStart: Int = 48,
    val topEnd: Int = 20,
    val bottomStart: Int = 20,
    val bottomEnd: Int = 48,
)

object AboutCardShapeStore {
    private val topStartKey = intPreferencesKey("about_md3_card_top_start")
    private val topEndKey = intPreferencesKey("about_md3_card_top_end")
    private val bottomStartKey = intPreferencesKey("about_md3_card_bottom_start")
    private val bottomEndKey = intPreferencesKey("about_md3_card_bottom_end")

    fun observe(context: PlatformContext) = AppPreferencesStoreFactory.get(context, "settings_prefs").data.map { preferences ->
        val defaults = AboutCardShapeSettings()
        AboutCardShapeSettings(
            topStart = preferences[topStartKey] ?: defaults.topStart,
            topEnd = preferences[topEndKey] ?: defaults.topEnd,
            bottomStart = preferences[bottomStartKey] ?: defaults.bottomStart,
            bottomEnd = preferences[bottomEndKey] ?: defaults.bottomEnd,
        )
    }.distinctUntilChanged()

    suspend fun save(context: PlatformContext, settings: AboutCardShapeSettings) {
        AppPreferencesStoreFactory.get(context, "settings_prefs").edit {
            it[topStartKey] = settings.topStart
            it[topEndKey] = settings.topEnd
            it[bottomStartKey] = settings.bottomStart
            it[bottomEndKey] = settings.bottomEnd
        }
    }
}
