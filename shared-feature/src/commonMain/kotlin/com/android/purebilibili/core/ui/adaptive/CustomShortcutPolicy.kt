package com.android.purebilibili.core.ui.adaptive

import androidx.compose.runtime.compositionLocalOf

enum class ShortcutScope {
    App,
    Player,
}

data class CustomKeyBinding(
    val keyCode: Int,
    val modifiers: Int = 0,
)

enum class CustomShortcutSlot(
    val storageId: String,
    val scope: ShortcutScope,
    val defaultBinding: CustomKeyBinding,
) {
    AppOpenSearch("app_open_search", ShortcutScope.App, CustomKeyBinding(39, 4096)),
    AppOpenSettings("app_open_settings", ShortcutScope.App, CustomKeyBinding(55, 4096)),
    PlayerPlayPause("player_play_pause", ShortcutScope.Player, CustomKeyBinding(62)),
    PlayerTheaterMode("player_theater_mode", ShortcutScope.Player, CustomKeyBinding(48)),
    PlayerFullscreen("player_fullscreen", ShortcutScope.Player, CustomKeyBinding(34)),
    PlayerMute("player_mute", ShortcutScope.Player, CustomKeyBinding(41)),
    PlayerDanmaku("player_danmaku", ShortcutScope.Player, CustomKeyBinding(32)),
    PlayerLike("player_like", ShortcutScope.Player, CustomKeyBinding(45)),
    PlayerCoin("player_coin", ShortcutScope.Player, CustomKeyBinding(51)),
    PlayerFavorite("player_favorite", ShortcutScope.Player, CustomKeyBinding(33)),
    PlayerTriple("player_triple", ShortcutScope.Player, CustomKeyBinding(46)),
    PlayerScreenshot("player_screenshot", ShortcutScope.Player, CustomKeyBinding(47)),
    PlayerLock("player_lock", ShortcutScope.Player, CustomKeyBinding(40)),
    PlayerPreviousPart("player_prev_part", ShortcutScope.Player, CustomKeyBinding(71)),
    PlayerNextPart("player_next_part", ShortcutScope.Player, CustomKeyBinding(72)),
    ;

    companion object {
        private val byId = entries.associateBy { it.storageId }
        fun fromStorageId(id: String): CustomShortcutSlot? = byId[id]
    }
}

sealed interface CustomKeyValidationResult {
    data object Valid : CustomKeyValidationResult
    data class Invalid(val reason: String) : CustomKeyValidationResult
}

private const val SUPPORTED_MODIFIER_MASK =
    4096 or 1 or 2 or 65536

private val MODIFIER_ONLY_KEY_CODES = setOf(
    59,
    60,
    113,
    114,
    57,
    58,
    117,
    118,
    115,
    143,
    116,
    119,
)

private val RESERVED_SYSTEM_KEY_CODES = setOf(
    0,
    4,
    3,
    187,
    26,
    111,
)

private val TEXT_EDITING_CTRL_KEYS = setOf(
    29,
    31,
    50,
    52,
    54,
)

fun normalizeShortcutModifiers(metaState: Int): Int = metaState and SUPPORTED_MODIFIER_MASK

fun validateCustomKeyBinding(
    slot: CustomShortcutSlot,
    binding: CustomKeyBinding,
): CustomKeyValidationResult {
    if (binding.keyCode in MODIFIER_ONLY_KEY_CODES) {
        return CustomKeyValidationResult.Invalid("请按下具体按键，不能仅按修饰键")
    }
    if (binding.keyCode in RESERVED_SYSTEM_KEY_CODES) {
        return CustomKeyValidationResult.Invalid("该按键为系统保留键，无法绑定")
    }
    val modifiers = normalizeShortcutModifiers(binding.modifiers)
    return when (slot.scope) {
        ShortcutScope.App -> {
            if (modifiers != 4096) {
                CustomKeyValidationResult.Invalid("应用级快捷键需使用 Ctrl 组合键")
            } else if (binding.keyCode in TEXT_EDITING_CTRL_KEYS) {
                CustomKeyValidationResult.Invalid("该组合键为文本编辑默认快捷键，无法占用")
            } else {
                CustomKeyValidationResult.Valid
            }
        }
        ShortcutScope.Player -> {
            if (modifiers != 0 && modifiers != 1) {
                CustomKeyValidationResult.Invalid("播放器快捷键仅支持单键或 Shift 组合")
            } else {
                CustomKeyValidationResult.Valid
            }
        }
    }
}

data class CustomShortcutOverrides(
    val bindings: Map<CustomShortcutSlot, CustomKeyBinding> = emptyMap(),
) {
    val isEmpty: Boolean
        get() = bindings.isEmpty()

    fun bindingFor(slot: CustomShortcutSlot): CustomKeyBinding =
        bindings[slot] ?: slot.defaultBinding

    fun isCustomized(slot: CustomShortcutSlot): Boolean = slot in bindings

    fun findConflict(
        slot: CustomShortcutSlot,
        binding: CustomKeyBinding,
    ): CustomShortcutSlot? {
        val normalized = binding.copy(modifiers = normalizeShortcutModifiers(binding.modifiers))
        return CustomShortcutSlot.entries.firstOrNull { candidate ->
            candidate != slot &&
                candidate.scope == slot.scope &&
                bindingFor(candidate) == normalized
        }
    }

    fun withBinding(
        slot: CustomShortcutSlot,
        binding: CustomKeyBinding,
    ): CustomShortcutOverrides {
        val normalized = binding.copy(modifiers = normalizeShortcutModifiers(binding.modifiers))
        val updated = bindings.toMutableMap()
        // 解除同作用域内占用同一按键的冲突槽位：若冲突槽原本是自定义，恢复其默认；若冲突槽的默认键被占用，则将其设为无绑定前的互换或保留显式覆写。
        val conflicting = findConflict(slot, normalized)
        if (conflicting != null) {
            if (conflicting in updated) {
                updated.remove(conflicting)
            } else {
                // 冲突槽使用的是默认键：将冲突槽与当前槽原键位互换，确保两个功能均可达且不冲突。
                updated[conflicting] = bindingFor(slot)
            }
        }
        if (normalized == slot.defaultBinding) {
            updated.remove(slot)
        } else {
            updated[slot] = normalized
        }
        return CustomShortcutOverrides(updated)
    }

    fun resetSlot(slot: CustomShortcutSlot): CustomShortcutOverrides =
        if (slot in bindings) CustomShortcutOverrides(bindings - slot) else this
}

val LocalKeyboardShortcutOverrides = compositionLocalOf { CustomShortcutOverrides() }

fun encodeCustomShortcutOverrides(overrides: CustomShortcutOverrides): String {
    if (overrides.bindings.isEmpty()) return ""
    return overrides.bindings.entries
        .sortedBy { it.key.ordinal }
        .joinToString(separator = ";") { (slot, binding) ->
            "${slot.storageId}=${binding.keyCode}:${normalizeShortcutModifiers(binding.modifiers)}"
        }
}

fun decodeCustomShortcutOverrides(raw: String?): CustomShortcutOverrides {
    if (raw.isNullOrBlank()) return CustomShortcutOverrides()
    val decoded = linkedMapOf<CustomShortcutSlot, CustomKeyBinding>()
    raw.split(';').forEach { token ->
        val parts = token.split('=')
        if (parts.size != 2) return@forEach
        val slot = CustomShortcutSlot.fromStorageId(parts[0].trim()) ?: return@forEach
        val keyParts = parts[1].split(':')
        if (keyParts.size != 2) return@forEach
        val keyCode = keyParts[0].toIntOrNull() ?: return@forEach
        val modifiers = normalizeShortcutModifiers(keyParts[1].toIntOrNull() ?: return@forEach)
        val binding = CustomKeyBinding(keyCode = keyCode, modifiers = modifiers)
        if (validateCustomKeyBinding(slot, binding) == CustomKeyValidationResult.Valid && binding != slot.defaultBinding) {
            decoded[slot] = binding
        }
    }
    return CustomShortcutOverrides(decoded)
}

const val CUSTOM_SHORTCUT_EXPORT_PREFIX = "bilipai-shortcuts:v1:"

fun exportCustomShortcutConfigText(overrides: CustomShortcutOverrides): String =
    CUSTOM_SHORTCUT_EXPORT_PREFIX + encodeCustomShortcutOverrides(overrides)

fun importCustomShortcutConfigText(raw: String?): CustomShortcutOverrides? {
    val trimmed = raw?.trim() ?: return null
    if (!trimmed.startsWith(CUSTOM_SHORTCUT_EXPORT_PREFIX)) return null
    val payload = trimmed.removePrefix(CUSTOM_SHORTCUT_EXPORT_PREFIX)
    return decodeCustomShortcutOverrides(payload)
}

fun formatCustomKeyBinding(binding: CustomKeyBinding): String {
    val modifiers = normalizeShortcutModifiers(binding.modifiers)
    val parts = ArrayList<String>(3)
    if ((modifiers and 4096) != 0) parts += "Ctrl"
    if ((modifiers and 2) != 0) parts += "Alt"
    if ((modifiers and 1) != 0) parts += "Shift"
    if ((modifiers and 65536) != 0) parts += "Meta"
    parts += formatKeyCodeLabel(binding.keyCode)
    return parts.joinToString("+")
}

private fun formatKeyCodeLabel(keyCode: Int): String = when (keyCode) {
    62 -> "Space"
    66, 160 -> "Enter"
    61 -> "Tab"
    67 -> "Backspace"
    112 -> "Delete"
    21 -> "←"
    22 -> "→"
    19 -> "↑"
    20 -> "↓"
    55 -> ","
    56 -> "."
    76 -> "/"
    73 -> "\\"
    74 -> ";"
    75 -> "'"
    71 -> "["
    72 -> "]"
    69 -> "-"
    70 -> "="
    68 -> "`"
    in 29..54 -> ('A' + (keyCode - 29)).toString()
    in 7..16 -> ('0' + (keyCode - 7)).toString()
    in 144..153 -> "Num${keyCode - 144}"
    in 131..142 -> "F${keyCode - 131 + 1}"
    else -> formatUnknownKeyCodeLabel(keyCode)
}
