package com.android.purebilibili.core.database

import androidx.room.migration.Migration
import com.android.purebilibili.core.platform.DesktopDatabaseSupport
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.store.AudioLibraryDatabase
import com.android.purebilibili.core.store.AudioLibraryDatabaseConstructor

actual object AppDatabaseFactory {
    private val lock = Any()

    actual fun <T> synchronizedLock(block: () -> T): T = synchronized(lock) { block() }

    actual fun createAppDatabase(
        context: PlatformContext,
        dbName: String,
        migrations: Array<Migration>,
    ): AppDatabase {
        val normalizedName = if (dbName.endsWith(".db")) dbName else "$dbName.db"
        val builder = DesktopDatabaseSupport.databaseBuilder<AppDatabase>(
            context = context,
            fileName = normalizedName,
            factory = AppDatabaseConstructor::initialize,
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
        val normalizedName = if (dbName.endsWith(".db")) dbName else "$dbName.db"
        return DesktopDatabaseSupport.databaseBuilder<AudioLibraryDatabase>(
            context = context,
            fileName = normalizedName,
            factory = AudioLibraryDatabaseConstructor::initialize,
        ).build()
    }
}
