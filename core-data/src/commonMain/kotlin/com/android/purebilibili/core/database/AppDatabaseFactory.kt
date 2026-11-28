package com.android.purebilibili.core.database

import androidx.room.migration.Migration
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.store.AudioLibraryDatabase
import kotlin.concurrent.Volatile

expect object AppDatabaseFactory {
    fun <T> synchronizedLock(block: () -> T): T

    fun createAppDatabase(
        context: PlatformContext,
        dbName: String,
        migrations: Array<Migration>,
    ): AppDatabase

    fun createAudioLibraryDatabase(
        context: PlatformContext,
        dbName: String,
    ): AudioLibraryDatabase
}

object DatabaseModule {
    @Volatile
    private var database: AppDatabase? = null

    fun getDatabase(context: PlatformContext): AppDatabase {
        database?.let { return it }
        return AppDatabaseFactory.synchronizedLock {
            database ?: AppDatabaseFactory.createAppDatabase(
                context = context,
                dbName = "pure_bilibili.db",
                migrations = emptyArray(),
            ).also { database = it }
        }
    }
}
