package com.android.purebilibili.feature.privacy

import com.android.purebilibili.core.platform.LocalAuthBridge
import com.android.purebilibili.core.platform.PlatformContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

private val privacyAuthScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

actual fun authenticatePrivacyAccess(
    context: PlatformContext,
    request: PrivacyAuthenticationRequest,
    onResult: (PrivacyAuthenticationResult) -> Unit,
) {
    privacyAuthScope.launch {
        val outcome = LocalAuthBridge.authenticate(
            context = context,
            title = request.reason.title,
            subtitle = request.reason.subtitle,
        )
        if (outcome.authenticated) {
            onResult(PrivacyAuthenticationResult.Success)
        } else {
            val msg = when {
                outcome.cancelled -> "已取消解锁"
                !outcome.errorMessage.isNullOrBlank() -> outcome.errorMessage
                else -> "Windows Hello / PIN 解锁失败"
            }
            onResult(PrivacyAuthenticationResult.Failure(msg))
        }
    }
}
