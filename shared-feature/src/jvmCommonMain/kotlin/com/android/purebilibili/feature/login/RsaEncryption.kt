package com.android.purebilibili.feature.login

import com.android.purebilibili.core.platform.PlatformLog
import java.security.KeyFactory
import java.security.spec.X509EncodedKeySpec
import java.util.Base64
import javax.crypto.Cipher

/** RSA 加密工具，用于密码登录时加密密码。 */
object RsaEncryption {
    private const val TAG = "RsaEncryption"

    fun encryptPassword(password: String, publicKey: String, salt: String): String? {
        return encrypt(salt + password, publicKey)
    }

    fun encrypt(value: String, publicKey: String): String? {
        return try {
            val keyStr = publicKey
                .replace("-----BEGIN PUBLIC KEY-----", "")
                .replace("-----END PUBLIC KEY-----", "")
                .replace("\\s+".toRegex(), "")

            val keyBytes = Base64.getDecoder().decode(keyStr)
            val keySpec = X509EncodedKeySpec(keyBytes)
            val keyFactory = KeyFactory.getInstance("RSA")
            val pubKey = keyFactory.generatePublic(keySpec)

            val cipher = Cipher.getInstance("RSA/ECB/PKCS1Padding")
            cipher.init(Cipher.ENCRYPT_MODE, pubKey)
            val encryptedBytes = cipher.doFinal(value.toByteArray())
            Base64.getEncoder().encodeToString(encryptedBytes)
        } catch (e: Exception) {
            PlatformLog.e(TAG, "Failed to encrypt password", e)
            null
        }
    }
}
