package com.android.purebilibili.core.store

import com.android.purebilibili.core.platform.PlatformLog
import com.sun.jna.platform.win32.Crypt32Util
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

/**
 * Windows 10 DPAPI encryption for locally persisted login sessions via JNA [Crypt32Util].
 */
@OptIn(ExperimentalEncodingApi::class)
actual object SessionStorageCipher {
    private const val PREFIX = "dpapi:"
    private const val ANDROID_PREFIX = "v1:"
    private val base64 = Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT)

    actual fun encrypt(value: String): String? {
        if (value.isEmpty()) return value
        return try {
            val protectedBytes = Crypt32Util.cryptProtectData(value.toByteArray(Charsets.UTF_8))
            PREFIX + base64.encode(protectedBytes)
        } catch (failure: Throwable) {
            PlatformLog.e("SessionStorageCipher", "Win32 DPAPI encryption failed; skipping persistence", failure)
            null
        }
    }

    actual fun decrypt(value: String): String {
        if (value.isEmpty()) return ""
        if (value.startsWith(ANDROID_PREFIX)) return ""
        if (!value.startsWith(PREFIX)) return value
        return runCatching {
            val cipherBytes = base64.decode(value.removePrefix(PREFIX))
            val plainBytes = Crypt32Util.cryptUnprotectData(cipherBytes)
            String(plainBytes, Charsets.UTF_8)
        }.getOrElse { "" }
    }
}
