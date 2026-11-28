package com.android.purebilibili.core.store

import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import com.android.purebilibili.core.platform.KeyValueStoreFactory
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.appScopeContext

actual class DataSaverState private constructor(private val context: PlatformContext) {
    private val preferences = KeyValueStoreFactory.open(context, "data_saver")
    private var mode = SettingsManager.getDataSaverModeSync(context)

    actual val isOnWifi: Boolean = true
    private val activeState = mutableStateOf(resolveActive())
    actual val active: State<Boolean> = activeState

    private fun resolveActive(): Boolean = when (mode) {
        SettingsManager.DataSaverMode.OFF -> false
        SettingsManager.DataSaverMode.ALWAYS -> true
        SettingsManager.DataSaverMode.MOBILE_ONLY -> false
    }

    fun refresh() {
        mode = SettingsManager.DataSaverMode.fromValue(
            preferences.getInt("mode", SettingsManager.DataSaverMode.MOBILE_ONLY.value)
        )
        activeState.value = resolveActive()
    }

    actual companion object {
        @Volatile
        private var instance: DataSaverState? = null

        actual fun get(context: PlatformContext): DataSaverState = instance ?: synchronized(this) {
            instance ?: DataSaverState(context.appScopeContext()).also { instance = it }
        }
    }
}
