package com.android.purebilibili.feature.login

import com.android.purebilibili.core.platform.AppPaths
import com.android.purebilibili.core.platform.PlatformContext
import java.io.File
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec
import java.util.Base64

actual object BiliPaiTransferKeyStore {
    private const val KEY_FILE = "transfer_identity.key"
    private val lock = Any()
    @Volatile
    private var cached: KeyPair? = null

    actual fun getOrCreate(context: PlatformContext): KeyPair {
        cached?.let { return it }
        synchronized(lock) {
            cached?.let { return it }
            val file = File(AppPaths.configFile(context, KEY_FILE))
            val loaded = if (file.isFile) {
                runCatching {
                    val lines = file.readLines()
                    if (lines.size >= 2) {
                        val pubBytes = Base64.getDecoder().decode(lines[0].trim())
                        val privBytes = Base64.getDecoder().decode(lines[1].trim())
                        val kf = KeyFactory.getInstance("RSA")
                        KeyPair(
                            kf.generatePublic(X509EncodedKeySpec(pubBytes)),
                            kf.generatePrivate(PKCS8EncodedKeySpec(privBytes)),
                        )
                    } else null
                }.getOrNull()
            } else null
            if (loaded != null) {
                cached = loaded
                return loaded
            }
            val generated = KeyPairGenerator.getInstance("RSA").apply {
                initialize(2048)
            }.generateKeyPair()
            runCatching {
                file.parentFile?.mkdirs()
                val pub = Base64.getEncoder().encodeToString(generated.public.encoded)
                val priv = Base64.getEncoder().encodeToString(generated.private.encoded)
                file.writeText("$pub\n$priv\n")
                file.setReadable(false, false)
                file.setReadable(true, true)
                file.setWritable(false, false)
                file.setWritable(true, true)
            }
            cached = generated
            return generated
        }
    }
}
