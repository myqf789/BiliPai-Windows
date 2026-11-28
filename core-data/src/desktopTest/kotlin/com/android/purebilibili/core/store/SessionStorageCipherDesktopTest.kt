package com.android.purebilibili.core.store

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class SessionStorageCipherDesktopTest {

    @Test
    fun `dpapi encrypt and decrypt roundtrip preserves sensitive session text`() {
        val secret = "SESSDATA=abc123%2Cxyz; bili_jct=csrf-987654;中文会话"
        val encrypted = SessionStorageCipher.encrypt(secret)
        assertNotNull(encrypted)
        assertTrue(encrypted.startsWith("dpapi:"))
        assertNotEquals(secret, encrypted)
        assertFalse(encrypted.contains("abc123"))

        val decrypted = SessionStorageCipher.decrypt(encrypted)
        assertEquals(secret, decrypted)
    }

    @Test
    fun `empty string and invalid payloads behave safely`() {
        assertEquals("", SessionStorageCipher.encrypt(""))
        assertEquals("", SessionStorageCipher.decrypt(""))
        assertEquals("legacy_plaintext", SessionStorageCipher.decrypt("legacy_plaintext"))
        assertEquals("", SessionStorageCipher.decrypt("v1:invalid_android_payload"))
        assertEquals("", SessionStorageCipher.decrypt("dpapi:not-valid-dpapi-cipher"))
    }
}
