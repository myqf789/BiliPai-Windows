package com.android.purebilibili.core.platform

import java.util.Collections
import java.util.WeakHashMap

actual fun <K : Any, V> createWeakIdentityMutableMap(): MutableMap<K, V> =
    Collections.synchronizedMap(WeakHashMap())
