package com.android.purebilibili.core.bridge

import com.android.purebilibili.core.events.BrandSuccessEvents
import com.android.purebilibili.core.network.CoreDataActionEvents
import com.android.purebilibili.core.refresh.WatchLaterRefreshBus
import kotlin.concurrent.Volatile

/**
 * Wires `:core-data` event hooks to `:shared-feature` event buses and initializes shared runtime state.
 */
object SharedFeatureInit {
    @Volatile
    private var initialized = false

    fun ensureWired() {
        if (initialized) return
        initialized = true
        CoreDataActionEvents.onWatchLaterChanged = {
            WatchLaterRefreshBus.notifyChanged()
        }
        CoreDataActionEvents.onFollowChanged = { following ->
            BrandSuccessEvents.followChanged(following)
        }
        CoreDataActionEvents.onFavoriteSaved = {
            BrandSuccessEvents.favoriteSaved()
        }
    }
}
