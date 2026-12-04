package com.android.purebilibili.feature.privacy

import com.android.purebilibili.core.platform.AppRuntimeContext
import com.android.purebilibili.core.platform.PlatformContext

expect fun authenticatePrivacyAccess(
    context: PlatformContext = AppRuntimeContext.require(),
    request: PrivacyAuthenticationRequest,
    onResult: (PrivacyAuthenticationResult) -> Unit,
)
