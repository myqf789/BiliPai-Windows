package com.android.purebilibili.core.network

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** Shared IO scope for `:core-data` background caches without depending on `:shared-feature` `AppScope`. */
object CoreDataScope {
    private val job = SupervisorJob()
    val ioScope: CoroutineScope = CoroutineScope(job + Dispatchers.IO)
}
