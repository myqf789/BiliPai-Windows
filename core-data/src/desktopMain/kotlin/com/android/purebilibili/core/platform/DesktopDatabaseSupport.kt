package com.android.purebilibili.core.platform

import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlinx.coroutines.Dispatchers
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

/**
 * Room KMP `2.8.4` + `BundledSQLiteDriver` database support for Windows 10 Desktop.
 * Resolves all database files into portable `data/db/` (default `data/db/bilipai.db`).
 */
object DesktopDatabaseSupport {
    const val DEFAULT_DB_FILE_NAME = "bilipai.db"

    fun resolveDatabasePath(
        context: PlatformContext = AppRuntimeContext.require(),
        fileName: String = DEFAULT_DB_FILE_NAME,
    ): Path {
        val dbPath = Paths.get(AppPaths.dbFile(context, fileName)).toAbsolutePath().normalize()
        AppPaths.rejectUserAppDataPath(dbPath)
        dbPath.parent?.let { Files.createDirectories(it) }
        return dbPath
    }

    fun createBundledDriver(): BundledSQLiteDriver = BundledSQLiteDriver()

    inline fun <reified T : RoomDatabase> databaseBuilder(
        context: PlatformContext = AppRuntimeContext.require(),
        fileName: String = DEFAULT_DB_FILE_NAME,
        noinline factory: (() -> T)? = null,
    ): RoomDatabase.Builder<T> {
        val dbPath = resolveDatabasePath(context, fileName)
        val builder = if (factory != null) {
            Room.databaseBuilder<T>(name = dbPath.toString(), factory = factory)
        } else {
            Room.databaseBuilder<T>(name = dbPath.toString())
        }
        return builder
            .setDriver(createBundledDriver())
            .setQueryCoroutineContext(Dispatchers.IO)
    }

    fun openBundledConnection(
        context: PlatformContext = AppRuntimeContext.require(),
        fileName: String = DEFAULT_DB_FILE_NAME,
    ): SQLiteConnection {
        val dbPath = resolveDatabasePath(context, fileName)
        return createBundledDriver().open(dbPath.toString())
    }
}
