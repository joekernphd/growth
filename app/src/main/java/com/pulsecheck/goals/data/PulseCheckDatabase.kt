package com.pulsecheck.goals.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

@Database(
    entities = [TaskEntity::class, TaskCompletionEntity::class],
    version = 1,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class PulseCheckDatabase : RoomDatabase() {
    abstract fun taskDao(): TaskDao
    abstract fun completionDao(): CompletionDao

    companion object {
        @Volatile
        private var INSTANCE: PulseCheckDatabase? = null

        fun getInstance(context: Context): PulseCheckDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(context.applicationContext).also { INSTANCE = it }
            }
        }

        private fun buildDatabase(context: Context): PulseCheckDatabase {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
            return Room.databaseBuilder(
                context,
                PulseCheckDatabase::class.java,
                "pulsecheck_goals.db",
            )
                .addCallback(
                    object : Callback() {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            super.onCreate(db)
                            scope.launch {
                                val database = getInstance(context)
                                if (database.taskDao().count() == 0) {
                                    database.taskDao().insertAll(defaultStarterTasks())
                                }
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
