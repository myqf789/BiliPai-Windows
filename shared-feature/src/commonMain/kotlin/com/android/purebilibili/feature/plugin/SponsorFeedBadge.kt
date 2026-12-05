// 文件路径: feature/plugin/SponsorFeedBadge.kt
package com.android.purebilibili.feature.plugin

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import com.android.purebilibili.core.platform.LocalPlatformContext
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.monotonicElapsedMs
import com.android.purebilibili.core.plugin.BuiltinPluginIds
import com.android.purebilibili.core.plugin.PluginManager
import com.android.purebilibili.core.ui.components.LocalListAuxiliaryWorkAllowed
import com.android.purebilibili.core.ui.components.LocalPageImageLoadingAllowed
import com.android.purebilibili.core.ui.rememberVisualWorkActive
import com.android.purebilibili.data.model.response.SponsorCategory
import com.android.purebilibili.data.model.response.SponsorSegment
import com.android.purebilibili.feature.home.components.cards.LocalHomeCardAuxiliaryWorkAllowed
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

const val SPONSOR_FEED_BADGE_LABEL = "恰饭"

fun resolveSponsorFeedBadgeLabel(segments: List<SponsorSegment>): String? {
    return if (segments.any { it.category == SponsorCategory.SPONSOR }) {
        SPONSOR_FEED_BADGE_LABEL
    } else {
        null
    }
}

internal expect suspend fun fetchSponsorFeedBadgeSegments(
    bvid: String,
    baseUrl: String,
): List<SponsorSegment>

internal object SponsorFeedBadgeStore {
    private const val CACHE_LIMIT = 256
    private const val CACHE_TTL_MS = 30 * 60 * 1000L

    private data class CachedFeedBadge(val label: String?, val expiresAtMs: Long)

    private val cache = LinkedHashMap<String, CachedFeedBadge>()
    private val cacheMutex = Mutex()
    private val requests = Mutex()

    private suspend fun cachedBadge(bvid: String): CachedFeedBadge? = cacheMutex.withLock {
        cache[bvid]?.takeIf { it.expiresAtMs > monotonicElapsedMs() }?.also {
            cache.remove(bvid)
            cache[bvid] = it
        }
    }

    suspend fun badgeLabel(context: PlatformContext, bvid: String): String? {
        cachedBadge(bvid)?.let { return it.label }
        return requests.withLock {
            cachedBadge(bvid)?.let { return@withLock it.label }
            queryBadgeLabel(context, bvid)
        }
    }

    private suspend fun queryBadgeLabel(context: PlatformContext, bvid: String): String? {
        val label = resolveSponsorFeedBadgeLabel(
            fetchSponsorFeedBadgeSegments(
                bvid = bvid,
                baseUrl = loadSponsorBlockConfig(context).serverBaseUrl,
            )
        )
        currentCoroutineContext().ensureActive()
        cacheMutex.withLock {
            cache.remove(bvid)
            cache[bvid] = CachedFeedBadge(label, monotonicElapsedMs() + CACHE_TTL_MS)
            while (cache.size > CACHE_LIMIT) {
                cache.remove(cache.keys.first())
            }
        }
        return label
    }
}

@Composable
fun rememberSponsorFeedBadgeLabel(bvid: String): String? {
    val context = LocalPlatformContext.current
    val workAllowed = rememberVisualWorkActive() && LocalPageImageLoadingAllowed.current &&
        LocalListAuxiliaryWorkAllowed.current && LocalHomeCardAuxiliaryWorkAllowed.current
    val enabled by produceState(initialValue = false, context) {
        combine(
            PluginManager.pluginsFlow.map { plugins ->
                plugins.any { it.plugin.id == BuiltinPluginIds.SPONSOR_BLOCK && it.enabled }
            },
            sponsorBlockFeedBadgeEnabledFlow(context),
        ) { pluginEnabled, badgeEnabled ->
            pluginEnabled && badgeEnabled
        }.distinctUntilChanged().collectLatest { value = it }
    }
    return key(bvid) {
        val label by produceState<String?>(initialValue = null, bvid, enabled, workAllowed) {
            if (!enabled || bvid.isBlank()) {
                value = null
                return@produceState
            }
            if (!workAllowed) return@produceState
            delay(180)
            value = SponsorFeedBadgeStore.badgeLabel(context, bvid)
        }
        remember(enabled, label) { if (enabled) label else null }
    }
}
