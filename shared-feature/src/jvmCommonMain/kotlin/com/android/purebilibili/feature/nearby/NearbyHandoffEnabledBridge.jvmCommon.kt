package com.android.purebilibili.feature.nearby

import com.android.purebilibili.core.platform.PlatformContext
import kotlinx.coroutines.flow.Flow

actual fun observeNearbyHandoffEnabled(context: PlatformContext): Flow<Boolean> =
    NearbyHandoffRuntime.getInstance(context).enabled
