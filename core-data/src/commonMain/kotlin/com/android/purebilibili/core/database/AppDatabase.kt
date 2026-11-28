package com.android.purebilibili.core.database

import androidx.room.ConstructedBy
import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.RoomDatabaseConstructor
import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL
import com.android.purebilibili.core.database.dao.BlockedUpDao
import com.android.purebilibili.core.database.dao.CommentFraudDao
import com.android.purebilibili.core.database.dao.SearchHistoryDao
import com.android.purebilibili.core.database.entity.BlockedUp
import com.android.purebilibili.core.database.entity.CommentFraudRecord
import com.android.purebilibili.core.database.entity.SearchHistory
import com.android.purebilibili.core.platform.PlatformContext
import kotlin.concurrent.Volatile

@Suppress("NO_ACTUAL_FOR_EXPECT")
expect object AppDatabaseConstructor : RoomDatabaseConstructor<AppDatabase> {
    override fun initialize(): AppDatabase
}

@Database(
    entities = [SearchHistory::class, BlockedUp::class, CommentFraudRecord::class],
    version = 7,
    exportSchema = false,
)
@ConstructedBy(AppDatabaseConstructor::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun searchHistoryDao(): SearchHistoryDao
    abstract fun blockedUpDao(): BlockedUpDao
    abstract fun commentFraudDao(): CommentFraudDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: PlatformContext): AppDatabase {
            INSTANCE?.let { return it }
            return AppDatabaseFactory.synchronizedLock {
                INSTANCE ?: AppDatabaseFactory.createAppDatabase(
                    context = context,
                    dbName = "app_database",
                    migrations = arrayOf(MIGRATION_3_4, MIGRATION_6_7),
                ).also { INSTANCE = it }
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(connection: SQLiteConnection) {
                connection.execSQL("ALTER TABLE comment_fraud_records ADD COLUMN proto3_payload TEXT")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(connection: SQLiteConnection) {
                connection.execSQL("ALTER TABLE blocked_ups ADD COLUMN level INTEGER")
                connection.execSQL("ALTER TABLE blocked_ups ADD COLUMN sign TEXT NOT NULL DEFAULT ''")
                connection.execSQL("ALTER TABLE blocked_ups ADD COLUMN vipLabel TEXT NOT NULL DEFAULT ''")
                connection.execSQL("ALTER TABLE blocked_ups ADD COLUMN officialTitle TEXT NOT NULL DEFAULT ''")
                connection.execSQL("ALTER TABLE blocked_ups ADD COLUMN follower INTEGER")
                connection.execSQL("ALTER TABLE blocked_ups ADD COLUMN archiveCount INTEGER")
                connection.execSQL("ALTER TABLE blocked_ups ADD COLUMN isDeleted INTEGER NOT NULL DEFAULT 0")
                connection.execSQL("ALTER TABLE blocked_ups ADD COLUMN lastSyncedAt INTEGER")
            }
        }
    }
}
