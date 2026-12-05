package com.android.purebilibili.feature.nearby

import com.android.purebilibili.core.platform.PlatformContext
import kotlinx.coroutines.flow.Flow

expect fun observeNearbyHandoffEnabled(context: PlatformContext): Flow<Boolean>
