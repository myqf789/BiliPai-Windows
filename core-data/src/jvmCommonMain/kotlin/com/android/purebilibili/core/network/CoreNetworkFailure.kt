package com.android.purebilibili.core.network

import kotlinx.coroutines.CancellationException
import java.util.Collections
import java.util.IdentityHashMap

internal fun shouldReportNetworkFailure(callCanceled: Boolean, throwable: Throwable): Boolean {
    if (callCanceled) return false
    var cause: Throwable? = throwable
    val visited = Collections.newSetFromMap(IdentityHashMap<Throwable, Boolean>())
    while (cause != null && visited.add(cause)) {
        if (cause is CancellationException) return false
        if (cause.message?.trim()?.lowercase() in setOf("canceled", "cancelled")) return false
        cause = cause.cause
    }
    return true
}
