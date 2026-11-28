package com.android.purebilibili.core.store

import androidx.compose.runtime.State
import com.android.purebilibili.core.platform.PlatformContext

/** 进程级省流量与默认网络快照：系统查询只用于初始化，后续由设置与网络回调更新。 */
expect class DataSaverState {
    val isOnWifi: Boolean
    val active: State<Boolean>

    companion object {
        fun get(context: PlatformContext): DataSaverState
    }
}
