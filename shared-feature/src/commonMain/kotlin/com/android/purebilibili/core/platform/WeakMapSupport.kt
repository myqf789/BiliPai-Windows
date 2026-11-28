package com.android.purebilibili.core.platform

expect fun <K : Any, V> createWeakIdentityMutableMap(): MutableMap<K, V>
