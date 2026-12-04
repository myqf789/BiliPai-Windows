package com.android.purebilibili.core.plugin.skin

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.core.platform.KeyValueStoreFactory
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.appScopeContext
import com.android.purebilibili.core.platform.edit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

private const val UI_SKIN_PREFS = "ui_skin_settings"
private const val KEY_ENABLED = "enabled"
private const val KEY_SELECTED_SKIN_ID = "selected_skin_id"
private const val KEY_SELECTED_INSTALL_ID = "selected_install_id"
private const val KEY_DISABLED_SURFACES = "disabled_surfaces"
private const val KEY_CUSTOM_FAN_NUMBER = "custom_fan_number"
private const val KEY_TONE_POLICY = "tone_policy"

object UiSkinSettingsStore {

    private val revision = MutableStateFlow(0L)

    fun observe(context: PlatformContext): Flow<UiSkinState> {
        val appContext = context.appScopeContext()
        return revision
            .map { readState(appContext) }
            .distinctUntilChanged()
    }

    fun readSelection(context: PlatformContext): UiSkinSelection {
        val prefs = KeyValueStoreFactory.open(context.appScopeContext(), UI_SKIN_PREFS)
        val disabledNames = prefs.getStringSet(KEY_DISABLED_SURFACES, emptySet()).orEmpty()
        val disabledSurfaces = disabledNames.mapNotNullTo(linkedSetOf()) { name ->
            UiSkinSurface.entries.find { it.name == name }
        }
        val toneName = prefs.getString(KEY_TONE_POLICY, UiSkinTonePolicy.AUTO.name)
        val tonePolicy = UiSkinTonePolicy.entries.find { it.name == toneName } ?: UiSkinTonePolicy.AUTO
        return UiSkinSelection(
            enabled = prefs.getBoolean(KEY_ENABLED, false),
            selectedSkinId = prefs.getString(KEY_SELECTED_SKIN_ID, null),
            selectedInstallId = prefs.getString(KEY_SELECTED_INSTALL_ID, null),
            disabledSurfaces = disabledSurfaces,
            customFanNumber = prefs.getString(KEY_CUSTOM_FAN_NUMBER, "000088") ?: "000088",
            tonePolicy = tonePolicy,
        )
    }

    fun readState(context: PlatformContext): UiSkinState {
        return resolveUiSkinState(
            selection = readSelection(context),
            installedSkins = UiSkinInstallStore.createDefault(context).listInstalledPackages()
        )
    }

    fun setSelection(
        context: PlatformContext,
        selection: UiSkinSelection
    ) {
        val appContext = context.appScopeContext()
        val current = readSelection(appContext)
        val switchingSkin = selection.selectedInstallId != null &&
            selection.selectedInstallId != current.selectedInstallId
        val effectiveDisabled = if (switchingSkin && selection.disabledSurfaces.isEmpty()) {
            emptySet()
        } else {
            selection.disabledSurfaces
        }
        val effectiveFanNo = selection.customFanNumber.ifBlank { current.customFanNumber }
        val effectiveTone = if (switchingSkin && selection.tonePolicy == UiSkinTonePolicy.AUTO) {
            UiSkinTonePolicy.AUTO
        } else {
            selection.tonePolicy
        }
        KeyValueStoreFactory.open(appContext, UI_SKIN_PREFS).edit {
            putBoolean(KEY_ENABLED, selection.enabled)
            putString(KEY_SELECTED_SKIN_ID, selection.selectedSkinId)
            putString(KEY_SELECTED_INSTALL_ID, selection.selectedInstallId)
            putStringSet(KEY_DISABLED_SURFACES, effectiveDisabled.mapTo(linkedSetOf()) { it.name })
            putString(KEY_CUSTOM_FAN_NUMBER, effectiveFanNo)
            putString(KEY_TONE_POLICY, effectiveTone.name)
        }
        revision.value += 1L
    }

    fun setTonePolicy(
        context: PlatformContext,
        tonePolicy: UiSkinTonePolicy,
    ) {
        val current = readSelection(context)
        setSelection(context, current.copy(tonePolicy = tonePolicy))
    }

    fun setSurfaceEnabled(
        context: PlatformContext,
        surface: UiSkinSurface,
        enabled: Boolean,
    ) {
        val current = readSelection(context)
        val updatedDisabled = if (enabled) {
            current.disabledSurfaces - surface
        } else {
            current.disabledSurfaces + surface
        }
        setSelection(context, current.copy(disabledSurfaces = updatedDisabled))
    }

    fun setCustomFanNumber(
        context: PlatformContext,
        fanNumber: String,
    ) {
        val normalized = fanNumber.filter(Char::isDigit).take(8).ifBlank { "000088" }.padStart(6, '0')
        val current = readSelection(context)
        setSelection(context, current.copy(customFanNumber = normalized))
    }
}

@Composable
fun rememberUiSkinState(context: PlatformContext): State<UiSkinState> {
    return UiSkinSettingsStore.observe(context).collectAsStateWithLifecycle(initialValue = UiSkinState())
}
