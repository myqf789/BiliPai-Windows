package com.android.purebilibili.core.platform

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.android.purebilibili.core.store.MultiProcessPreferences
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import java.nio.file.Files
import java.nio.file.Paths
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.deleteRecursively
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AppPreferencesStoreFactoryDesktopTest {

    @OptIn(ExperimentalPathApi::class)
    @Test
    fun `datastore preferences and key value store persist under portable data config dir`() = runBlocking {
        val buildTmp = Paths.get("build", "tmp").toAbsolutePath().normalize()
        Files.createDirectories(buildTmp)
        val tempDir = Files.createTempDirectory(buildTmp, "core-data-prefs-test")
        try {
            val config = AppPaths.resolve(overrideDataDir = tempDir.resolve("data").toString())
            val context = PlatformContext(config)

            val store = MultiProcessPreferences.get(context, "desktop_test_prefs")
            val keyStr = stringPreferencesKey("greeting")
            val keyBool = booleanPreferencesKey("enabled")
            store.edit { prefs ->
                prefs[keyStr] = "bilipai-win10"
                prefs[keyBool] = true
            }

            val loaded = store.data.first()
            assertEquals("bilipai-win10", loaded[keyStr])
            assertEquals(true, loaded[keyBool])

            val expectedPb = Paths.get(config.configDir, "desktop_test_prefs.preferences_pb")
            assertTrue(Files.isRegularFile(expectedPb))
            assertFalse(expectedPb.toString().contains("AppData", ignoreCase = true))

            val kv = KeyValueStoreFactory.open(context, "desktop_test_kv")
            kv.edit(commit = true) {
                putString("token", "secret-val")
                putLong("mid", 42L)
                putBoolean("vip", true)
                putStringSet("domains", setOf("a.com", "b.com"))
            }

            assertEquals("secret-val", kv.getString("token"))
            assertEquals(42L, kv.getLong("mid"))
            assertTrue(kv.getBoolean("vip"))
            assertEquals(setOf("a.com", "b.com"), kv.getStringSet("domains"))
            assertTrue(Files.isRegularFile(Paths.get(config.configDir, "desktop_test_kv.kv.json")))
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
