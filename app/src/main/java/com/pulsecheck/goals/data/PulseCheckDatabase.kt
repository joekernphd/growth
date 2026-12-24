package com.pulsecheck.goals.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [TaskEntity::class, TaskCompletionEntity::class],
    version = 2,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class PulseCheckDatabase : RoomDatabase() {
    abstract fun taskDao(): TaskDao
    abstract fun completionDao(): CompletionDao

    companion object {
        @Volatile
        private var INSTANCE: PulseCheckDatabase? = null

        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE tasks ADD COLUMN targetCount INTEGER NOT NULL DEFAULT 1",
                )
                db.execSQL(
                    "ALTER TABLE task_completions ADD COLUMN progressCount INTEGER NOT NULL DEFAULT 1",
                )
            }
        }

        fun getInstance(context: Context): PulseCheckDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(context.applicationContext).also { INSTANCE = it }
            }
        }

        private fun buildDatabase(context: Context): PulseCheckDatabase {
            return Room.databaseBuilder(
                context,
                PulseCheckDatabase::class.java,
                "pulsecheck_goals.db",
            )
                .addMigrations(MIGRATION_1_2)
                .addCallback(
                    object : Callback() {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            super.onCreate(db)
                            // Seed synchronously inside onCreate so the very first query and
                            // rollover schedule immediately see the starter goals.
                            defaultStarterTasks().forEach { task ->
                                val values = ContentValues().apply {
                                    put("title", task.title)
                                    put("notes", task.notes)
                                    put("scheduleType", task.scheduleType.name)
                                    put("resetHour", task.resetHour)
                                    put("resetMinute", task.resetMinute)
                                    put("activeDaysMask", task.activeDaysMask)
                                    put("weeklyResetDay", task.weeklyResetDay)
                                    put("monthlyResetDay", task.monthlyResetDay)
                                    put("colorHex", task.colorHex)
                                    put("targetCount", task.targetCount)
                                    put("isPaused", if (task.isPaused) 1 else 0)
                                    put("sortOrder", task.sortOrder)
                                    put("createdAtEpochMs", task.createdAtEpochMs)
                                }
                                db.insert("tasks", SQLiteDatabase.CONFLICT_IGNORE, values)
                            }
                        }
                    },
                )
                .build()
        }

        private fun defaultStarterTasks(): List<TaskEntity> {
            val now = System.currentTimeMillis()
            return listOf(
                TaskEntity(
                    title = "Take daily medication",
                    notes = "Morning dose with water",
                    scheduleType = ScheduleType.DAILY,
                    resetHour = 4,
                    resetMinute = 0,
                    colorHex = 0xFF0F766E,
                    sortOrder = 0,
                    createdAtEpochMs = now,
                ),
                TaskEntity(
                    title = "Drink 8 glasses of water",
                    notes = "Stay hydrated throughout the day",
                    scheduleType = ScheduleType.DAILY,
                    resetHour = 4,
                    resetMinute = 0,
                    colorHex = 0xFF2563EB,
                    targetCount = 8,
                    sortOrder = 1,
                    createdAtEpochMs = now,
                ),
                TaskEntity(
                    title = "20-minute walk",
                    notes = "Mon, Wed, Fri outdoor break",
                    scheduleType = ScheduleType.SPECIFIC_DAYS,
                    activeDaysMask = 0b0010101, // Mon, Wed, Fri
                    resetHour = 4,
                    resetMinute = 0,
                    colorHex = 0xFF16A34A,
                    sortOrder = 2,
                    createdAtEpochMs = now,
                ),
                TaskEntity(
                    title = "Review weekly goals",
                    notes = "Check progress and plan next week",
                    scheduleType = ScheduleType.WEEKLY,
                    weeklyResetDay = 1, // Monday
                    resetHour = 4,
                    resetMinute = 0,
                    colorHex = 0xFF7C3AED,
                    sortOrder = 3,
                    createdAtEpochMs = now,
                ),
            )
        }
    }
}
