package com.android.purebilibili.feature.download

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.platform.LocalPlatformContext
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.appScopeContext
import com.android.purebilibili.core.store.DownloadPreferences
import com.android.purebilibili.core.store.DownloadPreferencesStore
import com.android.purebilibili.core.ui.components.AppCheckbox
import com.android.purebilibili.core.ui.components.AppText

@Stable
class DownloadPreferenceState(preferences: DownloadPreferences, initialQuality: Int) {
    var selectedQuality by mutableIntStateOf(initialQuality)
    var includeDanmaku by mutableStateOf(!preferences.rememberSelection || preferences.includeDanmaku)
    var includeSubtitle by mutableStateOf(!preferences.rememberSelection || preferences.includeSubtitle)
    var rememberSelection by mutableStateOf(preferences.rememberSelection)
    var saving by mutableStateOf(false)
        private set

    suspend fun confirm(context: PlatformContext, onConfirm: (Int, DownloadOptions) -> Unit) {
        if (saving) return
        val quality = selectedQuality
        val options = DownloadOptions(
            includeDanmaku = includeDanmaku,
            includeSubtitle = includeSubtitle,
        )
        val preferences = DownloadPreferences(
            rememberSelection = rememberSelection,
            quality = quality,
            includeDanmaku = includeDanmaku,
            includeSubtitle = includeSubtitle,
        )
        saving = true
        try {
            DownloadPreferencesStore.save(context, preferences)
            onConfirm(quality, options)
        } finally {
            saving = false
        }
    }
}

@Composable
fun rememberDownloadPreferenceState(
    qualityOptions: List<Pair<Int, String>>,
    currentQuality: Int,
): DownloadPreferenceState? {
    val context = LocalPlatformContext.current.appScopeContext()
    val state by produceState<DownloadPreferenceState?>(null, context) {
        val preferences = DownloadPreferencesStore.read(context)
        value = DownloadPreferenceState(
            preferences,
            resolvePreferredDownloadQuality(
                qualityOptions.map { it.first },
                preferences.quality.takeIf { preferences.rememberSelection },
                currentQuality,
            ),
        )
    }
    return state
}

@Composable
fun DownloadPreferenceControls(state: DownloadPreferenceState, modifier: Modifier = Modifier) {
    Column(modifier) {
        DownloadCheckboxRow(
            checked = state.includeDanmaku,
            onCheckedChange = { state.includeDanmaku = it },
            title = "同时缓存弹幕",
        )
        DownloadCheckboxRow(
            checked = state.includeSubtitle,
            onCheckedChange = { state.includeSubtitle = it },
            title = "同时缓存字幕",
        )
        DownloadCheckboxRow(
            checked = state.rememberSelection,
            onCheckedChange = { state.rememberSelection = it },
            title = "记住画质、弹幕和字幕选项",
        )
        AppText(
            text = if (state.rememberSelection) {
                "确认下载时保存，下次自动选中，可随时修改"
            } else {
                "开启后，下次下载会自动选中本次画质、弹幕和字幕选项"
            },
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
private fun DownloadCheckboxRow(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    title: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = onCheckedChange),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppCheckbox(checked = checked, onCheckedChange = null)
        AppText(text = title, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
    }
}
