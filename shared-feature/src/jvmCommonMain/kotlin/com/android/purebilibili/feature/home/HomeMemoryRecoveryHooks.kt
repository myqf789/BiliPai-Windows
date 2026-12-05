package com.android.purebilibili.feature.home

import androidx.compose.runtime.Composable
import kotlin.concurrent.Volatile

/**
 * Decouples `:shared-feature` home memory recovery from `:app`'s `MainActivity` and `FairMemoryNavigationRegistry`.
 */
object HomeMemoryRecoveryHooks {
    @Volatile
    var isHomeHost: (host: Any?) -> Boolean = { true }

    @Volatile
    var registerHome: (host: Any?, capture: () -> HomeFeedMemorySnapshot?) -> (() -> Unit) = { _, _ -> {} }
}

@Composable
internal expect fun currentHomeRecoveryHost(): Any?

@Composable
internal expect fun RegisterHomeMemoryCapture(capture: () -> HomeFeedMemorySnapshot?)
