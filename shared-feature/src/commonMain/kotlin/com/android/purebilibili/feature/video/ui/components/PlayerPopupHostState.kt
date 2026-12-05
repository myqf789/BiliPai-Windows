package com.android.purebilibili.feature.video.ui.components

import androidx.compose.runtime.Composable

/** 宿主退场或脱离窗口后停止创建原生弹窗；焦点由弹窗自行管理，不作为宿主退出依据。 */
@Composable
expect fun rememberPlayerPopupHostActive(onDismiss: () -> Unit): Boolean
