package com.android.purebilibili.core.database

import androidx.room.Room
import androidx.room.migration.Migration
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.appScopeContext
import com.android.purebilibili.core.store.AudioLibraryDatabase

actual object AppDatabaseFactory {
    private val lock = Any()

    actual fun <T> synchronizedLock(block: () -> T): T = synchronized(lock) { block() }

    actual fun createAppDatabase(
        context: PlatformContext,
        dbName: String,
        migrations: Array<Migration>,
    ): AppDatabase {
        val builder = Room.databaseBuilder(
            context.appScopeContext(),
            AppDatabase::class.java,
            dbName,
        )
        if (migrations.isNotEmpty()) {
            builder.addMigrations(*migrations)
        }
        return builder
            .fallbackToDestructiveMigration(dropAllTables = true)
            .build()
    }

    actual fun createAudioLibraryDatabase(
        context: PlatformContext,
        dbName: String,
    ): AudioLibraryDatabase {
        return Room.databaseBuilder(
            context.appScopeContext(),
            AudioLibraryDatabase::class.java,
            dbName,
        ).build()
    }
}
