package com.android.purebilibili.feature.login

import com.android.purebilibili.core.platform.PlatformContext
import java.security.KeyPair

/** Device identity for QR transfer; backed by AndroidKeyStore on Android and a config keyfile on Desktop. */
expect object BiliPaiTransferKeyStore {
    fun getOrCreate(context: PlatformContext): KeyPair
}
