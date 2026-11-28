package com.android.purebilibili.core.store

/** Encryption for locally persisted login sessions. */
expect object SessionStorageCipher {
    fun encrypt(value: String): String?
    fun decrypt(value: String): String
}
