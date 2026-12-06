package com.android.purebilibili.core.store

import com.android.purebilibili.core.network.AccountCookieSession
import com.android.purebilibili.core.network.AccountCookieStore
import com.android.purebilibili.core.network.WbiUtils
import com.android.purebilibili.core.platform.AppPaths
import com.android.purebilibili.core.platform.KeyValueStoreFactory
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.data.repository.SessionRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import java.nio.file.Files
import java.nio.file.Paths
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.deleteRecursively
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DesktopTokenManagerSessionRoundTripTest {

    @OptIn(ExperimentalPathApi::class)
    @Test
    fun `desktop login session save persists DPAPI tokens and normalized cookies and clears cleanly`() = runBlocking {
        val buildTmp = Paths.get("build", "tmp").toAbsolutePath().normalize()
        Files.createDirectories(buildTmp)
        val tempDir = Files.createTempDirectory(buildTmp, "desktop-token-session-test")
        val config = AppPaths.resolve(overrideDataDir = tempDir.resolve("data").toString())
        val context = PlatformContext(config)
        try {
            SessionRepository.save(
                context = context,
                sessData = "test-sess-value",
                csrf = "test-csrf-jct",
                buvid3 = "",
                mid = 12345678L,
                accessToken = "test-access-token",
                refreshToken = "test-refresh-token",
                accessTokenPlatform = TokenManager.ACCESS_TOKEN_PLATFORM_ANDROID_HD,
                cookies = mapOf(
                    "DedeUserID" to "12345678",
                    "SESSDATA" to "test-sess-value",
                    "bili_jct" to "test-csrf-jct",
                ),
            )

            assertEquals("test-sess-value", TokenManager.sessDataCache)
            assertEquals("test-csrf-jct", TokenManager.csrfCache)
            assertEquals(12345678L, TokenManager.midCache)
            assertEquals("test-access-token", TokenManager.accessTokenCache)
            assertEquals("test-refresh-token", TokenManager.refreshTokenCache)
            assertEquals(TokenManager.ACCESS_TOKEN_PLATFORM_ANDROID_HD, TokenManager.accessTokenPlatformCache)
            val generatedBuvid = TokenManager.buvid3Cache
            assertNotNull(generatedBuvid)
            assertTrue(generatedBuvid.endsWith("infoc"))
            assertFalse("-" in generatedBuvid)

            assertEquals("test-sess-value", TokenManager.getSessData(context).first())

            val sp = KeyValueStoreFactory.open(context, "token_backup_sp")
            val rawEncryptedSess = sp.getString("sessdata_backup", null)
            assertNotNull(rawEncryptedSess)
            assertTrue(rawEncryptedSess.startsWith("dpapi:"))
            assertEquals("test-sess-value", SessionStorageCipher.decrypt(rawEncryptedSess))

            val cookieMap = AccountCookieStore.read(context, AccountCookieSession.main())
            assertEquals("test-sess-value", cookieMap["SESSDATA"])
            assertEquals("test-csrf-jct", cookieMap["bili_jct"])
            assertEquals("12345678", cookieMap["DedeUserID"])
            assertEquals(generatedBuvid, cookieMap["buvid3"])
        } finally {
            TokenManager.clear(context)
            assertNull(TokenManager.sessDataCache)
            assertNull(TokenManager.midCache)
            assertNull(TokenManager.accessTokenCache)
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun `wbi sign with risk fingerprint injects required anti-risk params`() {
        val signed = WbiUtils.sign(
            params = mapOf("feed_version" to "V8", "ps" to "20", "fresh_idx" to "0"),
            imgKey = "7cd084941338484aae1ad9425b84077c",
            subKey = "4932caff0ff746eab6f01bf08b70ac45",
            includeRiskFingerprint = true,
        )
        assertTrue(signed.containsKey("wts"))
        assertTrue(signed.containsKey("w_rid"))
        assertEquals("[]", signed["dm_img_list"])
        assertTrue(!signed["dm_img_str"].isNullOrBlank())
        assertTrue(!signed["dm_cover_img_str"].isNullOrBlank())
        assertTrue(!signed["dm_img_inter"].isNullOrBlank())
    }
}
