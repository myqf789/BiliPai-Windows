package com.android.purebilibili.feature.video.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.core.platform.LocalPlatformContext
import com.android.purebilibili.core.store.player.PlayerBottomControlPlacement
import com.android.purebilibili.core.store.player.PlayerMenuConfiguration
import com.android.purebilibili.core.store.player.PlayerMenuStore

internal const val PLAYER_MENU_EDITOR_TITLE = "自定义菜单"

interface PlayerMenuEntry {
    val id: String
    val title: String
}

data class PlayerBottomControlOption(val title: String, val showInMenuByDefault: Boolean)

fun <Entry : PlayerMenuEntry> PlayerMenuConfiguration.orderedEntries(
    defaultEntries: List<Entry>,
): List<Entry> {
    val byId = defaultEntries.associateBy { it.id }
    return (order.mapNotNull(byId::get) + defaultEntries).distinct()
}

fun <Entry : PlayerMenuEntry> PlayerMenuConfiguration?.visibleEntries(
    defaultEntries: List<Entry>,
    available: Set<Entry>,
    overflowEntries: Set<Entry> = emptySet(),
): List<Entry> = if (this == null) {
    defaultEntries.filter { it in available }
} else {
    orderedEntries(defaultEntries).filter { entry ->
        entry in available && (entry in overflowEntries || when (bottomControlPlacements[entry.id]) {
            PlayerBottomControlPlacement.BOTTOM_BAR -> false
            PlayerBottomControlPlacement.MORE_MENU -> true
            null -> entry.id !in hidden
        })
    }
}

@Composable
fun rememberPlayerMenuConfiguration(store: PlayerMenuStore): PlayerMenuConfiguration? {
    val context = LocalPlatformContext.current
    return remember(context, store) { store.configuration(context) }
        .collectAsStateWithLifecycle(initialValue = null).value
}

class PlayerMenuEditorExitGuard {
    var dirty by mutableStateOf(false)
    var saving by mutableStateOf(false)
    var pendingExit by mutableStateOf<(() -> Unit)?>(null)
        private set

    fun request(action: () -> Unit) {
        if (allowDismiss(action)) action()
    }

    fun allowDismiss(action: () -> Unit): Boolean {
        if (saving) return false
        if (!dirty) return true
        pendingExit = action
        return false
    }

    fun resolve(discard: Boolean) {
        val action = pendingExit
        pendingExit = null
        if (discard && action != null) {
            dirty = false
            action()
        }
    }
}
