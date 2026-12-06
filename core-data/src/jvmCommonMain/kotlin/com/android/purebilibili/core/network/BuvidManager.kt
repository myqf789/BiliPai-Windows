package com.android.purebilibili.core.network

import com.android.purebilibili.core.store.StoredAccountSession
import com.android.purebilibili.core.store.TokenManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

/** 设备标识跟随账号 Cookie 保持稳定；每个会话在进程内至多激活一次。 */
object BuvidManager {
    private val mutex = Mutex()
    private val activatedSessions = mutableSetOf<String>()
    private val spiRefreshedSessions = mutableSetOf<String>()

    @OptIn(ExperimentalEncodingApi::class)
    internal fun buildActivationPayload(): String {
        val random = kotlin.random.Random
        val bytes = ByteArray(32) { random.nextInt(256).toByte() } +
            byteArrayOf(0, 0, 0, 0, 73, 69, 78, 68) + ByteArray(4) { random.nextInt(256).toByte() }
        val pngEnd = Base64.encode(bytes).takeLast(50)
        return buildJsonObject {
            put("3064", 1)
            put("39c8", "333.1387.fp.risk")
            put(
                "3c43",
                buildJsonObject {
                    put("adca", "Linux")
                    put("bfe9", pngEnd)
                },
            )
        }.toString()
    }

    /**
     * 确保当前会话具备 B 站风控校验所需的 `buvid3` / `buvid4` 及 `ExClimbWuzhi` 激活状态。
     * TV/HD 扫码或密码登录返回的 cookie_info 通常不包含 `buvid4`，补齐后再请求 Web WBI 接口可显著降低风控拦截/空列表概率。
     */
    suspend fun ensureWebRiskCookies(
        account: StoredAccountSession? = null,
        forceRefresh: Boolean = false,
    ): Unit = mutex.withLock {
        val session = account?.let(AccountCookieSession::from) ?: AccountCookieSession.main()
        val context = NetworkModule.appContext
        val currentCookies = AccountCookieStore.read(context, session)
        val missingBuvid4 = currentCookies["buvid4"].isNullOrBlank()
        val missingBuvid3 = currentCookies["buvid3"].isNullOrBlank()
        val needsSpi = forceRefresh ||
            ((missingBuvid4 || missingBuvid3) && spiRefreshedSessions.add(session.storageKey))

        if (needsSpi) {
            try {
                val spi = NetworkModule.buvidApi.getSpi()
                if (spi.code == 0 && spi.data != null) {
                    val spiData = spi.data
                    val updates = buildMap {
                        if (spiData.b_3.isNotBlank()) put("buvid3", spiData.b_3)
                        if (spiData.b_4.isNotBlank()) put("buvid4", spiData.b_4)
                    }
                    if (updates.isNotEmpty()) {
                        AccountCookieStore.update(context, session, updates)
                        if (account == null && spiData.b_3.isNotBlank() && spiData.b_3 != TokenManager.buvid3Cache) {
                            context?.let { TokenManager.saveBuvid3(it, spiData.b_3) }
                        }
                    }
                }
            } catch (cancelled: CancellationException) {
                spiRefreshedSessions.remove(session.storageKey)
                throw cancelled
            } catch (error: Exception) {
                if (forceRefresh) {
                    spiRefreshedSessions.remove(session.storageKey)
                }
                CoreDataLog.w("BuvidManager", "SPI buvid fetch failed: ${error.message}")
            }
        }

        ensureBuvid3Locked(account = account, forceActivate = forceRefresh)
    }

    suspend fun ensureBuvid3(account: StoredAccountSession? = null): Unit = mutex.withLock {
        ensureBuvid3Locked(account = account, forceActivate = false)
    }

    private suspend fun ensureBuvid3Locked(
        account: StoredAccountSession?,
        forceActivate: Boolean,
    ) {
        val session = account?.let(AccountCookieSession::from) ?: AccountCookieSession.main()
        val cookies = AccountCookieStore.read(NetworkModule.appContext, session)
        val key = session.storageKey + ":" + cookies["buvid3"].orEmpty()
        if (!forceActivate && !activatedSessions.add(key)) return
        if (forceActivate) {
            activatedSessions.add(key)
        }
        val api = if (account != null) NetworkModule.playbackApi() else NetworkModule.api
        try {
            val payload = buildActivationPayload()
            api.activateSessionBuvid(mapOf("payload" to payload))
        } catch (cancelled: CancellationException) {
            activatedSessions.remove(key)
            throw cancelled
        } catch (error: Exception) {
            CoreDataLog.w("BuvidManager", "Device activation failed: ${error.message}")
        }
    }
}
