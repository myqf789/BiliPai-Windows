package com.android.purebilibili.feature.home

import java.io.File

internal actual fun localFileImageModel(path: String): Any = File(path)
