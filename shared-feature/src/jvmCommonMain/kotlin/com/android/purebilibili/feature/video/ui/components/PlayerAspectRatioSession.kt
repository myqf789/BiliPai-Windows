package com.android.purebilibili.feature.video.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.PlatformToastBridge
import com.android.purebilibili.core.platform.createWeakIdentityMutableMap
import com.android.purebilibili.core.store.SettingsManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** 播放器与内容共同确定临时比例；分 P 和小窗接力复用，切换内容不串用。 */
class PlayerAspectRatioSession {
    private val mutableSelection = MutableStateFlow<VideoAspectRatio?>(null)
    val selection = mutableSelection.asStateFlow()
    fun select(ratio: VideoAspectRatio) { mutableSelection.value = ratio }

    suspend fun saveIfRemembered(context: PlatformContext, ratio: VideoAspectRatio) {
        try {
            SettingsManager.savePlayerFullscreenAspectRatio(context, ratio.toFullscreenAspectRatio())
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            PlatformToastBridge.show(context, "比例已临时应用，默认值保存失败，请稍后重试")
        }
    }
}

object PlayerAspectRatioSessions {
    private val owners = createWeakIdentityMutableMap<Any, LinkedHashMap<String, PlayerAspectRatioSession>>()

    @Synchronized
    fun forContent(owner: Any, contentKey: String): PlayerAspectRatioSession {
        val entries = owners.getOrPut(owner) { LinkedHashMap() }
        return entries.getOrPut(contentKey) { PlayerAspectRatioSession() }.also {
            while (entries.size > 16) entries.remove(entries.keys.first())
        }
    }
}

@Composable
fun rememberPlayerAspectRatioSession(owner: Any?, contentKey: String): PlayerAspectRatioSession =
    remember(owner, contentKey) {
        if (owner == null) PlayerAspectRatioSession() else PlayerAspectRatioSessions.forContent(owner, contentKey)
    }
