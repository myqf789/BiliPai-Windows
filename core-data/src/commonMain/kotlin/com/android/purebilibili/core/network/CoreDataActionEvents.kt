package com.android.purebilibili.core.network

import kotlin.concurrent.Volatile

/**
 * Decouples `:core-data` repositories (e.g. [com.android.purebilibili.data.repository.ActionRepository])
 * from `:shared-feature` event buses (`WatchLaterRefreshBus`, `BrandSuccessEvents`).
 */
object CoreDataActionEvents {
    @Volatile
    var onWatchLaterChanged: (() -> Unit)? = null

    @Volatile
    var onFollowChanged: ((Boolean) -> Unit)? = null

    @Volatile
    var onFavoriteSaved: (() -> Unit)? = null
}
