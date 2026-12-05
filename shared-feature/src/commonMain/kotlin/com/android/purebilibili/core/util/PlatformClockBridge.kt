package com.android.purebilibili.core.util

/**
 * Re-exports [com.android.purebilibili.core.platform.monotonicElapsedMs] in `core.util`
 * so existing callers importing from `com.android.purebilibili.core.util` resolve in KMP `commonMain`.
 */
fun monotonicElapsedMs(): Long = com.android.purebilibili.core.platform.monotonicElapsedMs()
