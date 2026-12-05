package com.android.purebilibili.feature.video.ui.components

import coil3.transform.Transformation

/**
 * 官方 cardbg 经常是 972×162 的透明画布，实际角色图案只占其中一小部分。
 * 在解码线程裁掉全透明边缘，才能以官方预期的视觉尺寸显示内容而不裁掉图案。
 */
internal expect object TransparentBoundsCropTransformation : Transformation
