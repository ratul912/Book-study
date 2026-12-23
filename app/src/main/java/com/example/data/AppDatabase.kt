package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        BookTimerEntity::class,
        ReadingSessionEntity::class,
        SessionItemEntity::class,
        ActiveSessionEntity::class,
        SadhanaTaskEntity::class,
        TaskCompletionEntity::class,
        ActiveTaskEntity::class,
    ],
    version = 2,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun bookTimerDao(): BookTimerDao
    abstract fun sessionHistoryDao(): SessionHistoryDao
    abstract fun activeSessionDao(): ActiveSessionDao
    abstract fun sadhanaTaskDao(): SadhanaTaskDao
    abstract fun taskCompletionDao(): TaskCompletionDao
    abstract fun activeTaskDao(): ActiveTaskDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE book_timers ADD COLUMN author TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE book_timers ADD COLUMN totalPages INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE book_timers ADD COLUMN readPages INTEGER NOT NULL DEFAULT 0")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS sadhana_tasks (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        name TEXT NOT NULL,
                        category TEXT NOT NULL,
                        durationMinutes INTEGER NOT NULL,
                        timerEnabled INTEGER NOT NULL,
                        reminderEnabled INTEGER NOT NULL,
                        reminderHour INTEGER NOT NULL,
                        reminderMinute INTEGER NOT NULL,
                        mantraName TEXT NOT NULL,
                        malaType INTEGER NOT NULL,
                        malaCount INTEGER NOT NULL,
                        sortOrder INTEGER NOT NULL,
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS task_completions (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        taskId INTEGER NOT NULL,
                        taskName TEXT NOT NULL,
                        category TEXT NOT NULL,
                        localDateKey TEXT NOT NULL,
                        completedAtMs INTEGER NOT NULL,
                        durationMs INTEGER NOT NULL,
                        japaCount INTEGER NOT NULL,
                        malaType INTEGER NOT NULL,
                        malaCount INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_task_completions_localDateKey ON task_completions (localDateKey)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_task_completions_taskId ON task_completions (taskId)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS active_task_state (
                        id INTEGER NOT NULL PRIMARY KEY,
                        taskId INTEGER NOT NULL,
                        taskName TEXT NOT NULL,
                        category TEXT NOT NULL,
                        phase TEXT NOT NULL,
                        durationMs INTEGER NOT NULL,
                        remainingMs INTEGER NOT NULL,
                        endWallMs INTEGER NOT NULL,
                        elapsedAccumulatedMs INTEGER NOT NULL,
                        startedAtWallMs INTEGER NOT NULL,
                        mantraName TEXT NOT NULL,
                        malaType INTEGER NOT NULL,
                        targetMalaCount INTEGER NOT NULL,
                        completedMalas INTEGER NOT NULL,
                        savedAtWallMs INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "joyguru_book_time.db",
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
