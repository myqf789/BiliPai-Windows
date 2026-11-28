package com.android.purebilibili.core.platform

import androidx.room.RoomDatabase
import androidx.sqlite.execSQL
import java.nio.file.Files
import java.nio.file.Paths
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.deleteRecursively
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private abstract class StubRoomDatabase : RoomDatabase()

class DesktopDatabaseSupportTest {

    @OptIn(ExperimentalPathApi::class)
    @Test
    fun `database path resolves to data db bilipai db and bundled sqlite driver reads and writes`() {
        val buildTmp = Paths.get("build", "tmp").toAbsolutePath().normalize()
        Files.createDirectories(buildTmp)
        val tempDir = Files.createTempDirectory(buildTmp, "core-data-db-test")
        try {
            val config = AppPaths.resolve(overrideDataDir = tempDir.resolve("data").toString())
            val context = PlatformContext(config)

            val dbPath = DesktopDatabaseSupport.resolveDatabasePath(context)
            assertEquals(Paths.get(config.dbDir, "bilipai.db").toAbsolutePath().normalize(), dbPath)
            assertFalse(dbPath.toString().contains("AppData", ignoreCase = true))

            val connection = DesktopDatabaseSupport.openBundledConnection(context)
            try {
                connection.execSQL("CREATE TABLE IF NOT EXISTS settings_kv (k TEXT PRIMARY KEY, v TEXT NOT NULL)")
                connection.execSQL("INSERT OR REPLACE INTO settings_kv (k, v) VALUES ('theme', 'liquid_glass')")
                connection.prepare("SELECT v FROM settings_kv WHERE k = 'theme'").use { stmt ->
                    assertTrue(stmt.step())
                    assertEquals("liquid_glass", stmt.getText(0))
                }
            } finally {
                connection.close()
            }

            assertTrue(Files.isRegularFile(dbPath))

            // Verify Room 2.8.4 builder wiring with BundledSQLiteDriver succeeds without Android Context
            DesktopDatabaseSupport.databaseBuilder<StubRoomDatabase>(
                context = context,
                factory = { error("builder configuration test only") },
            )
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
