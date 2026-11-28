package com.android.purebilibili.core.network

import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.PlatformLog
import kotlin.concurrent.Volatile

/** App-specific diagnostics are injected; data code never depends on an application module. */
data class CoreNetworkConfig(
    val debug: Boolean = false,
    val allowHardcodedDnsFallback: Boolean = false,
    val appVersionName: String = "0.10.6",
    val log: (String, String, String, Throwable?) -> Unit = { level, tag, message, error ->
        when (level) {
            "D" -> PlatformLog.d(tag, message)
            "E" -> PlatformLog.e(tag, message, error)
            "W" -> PlatformLog.w(tag, message, error)
        }
    },
    val reportApiError: (String, Int, String) -> Unit = { _, _, _ -> },
    val isPrivacyModeEnabled: (PlatformContext) -> Boolean = { false },
)

object CoreNetworkRuntime {
    @Volatile
    var config = CoreNetworkConfig()
        internal set
}

object CoreDataLog {
    fun d(tag: String, message: String) = CoreNetworkRuntime.config.log("D", tag, message, null)
    fun w(tag: String, message: String, error: Throwable? = null) =
        CoreNetworkRuntime.config.log("W", tag, message, error)
    fun e(tag: String, message: String, error: Throwable? = null) =
        CoreNetworkRuntime.config.log("E", tag, message, error)

    fun reportApiError(endpoint: String, httpCode: Int, errorMessage: String) =
        CoreNetworkRuntime.config.reportApiError(endpoint, httpCode, errorMessage)
}
