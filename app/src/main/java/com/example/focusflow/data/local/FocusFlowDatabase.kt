package com.example.focusflow.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [
        CategoryEntity::class,
        TaskEntity::class,
        SubtaskEntity::class,
        DailyTaskStatEntity::class,
        PomodoroSessionEntity::class
    ],
    version = 1,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class FocusFlowDatabase : RoomDatabase() {
    abstract fun categoryDao(): CategoryDao
    abstract fun taskDao(): TaskDao
    abstract fun subtaskDao(): SubtaskDao
    abstract fun dailyTaskStatDao(): DailyTaskStatDao
    abstract fun pomodoroSessionDao(): PomodoroSessionDao

    companion object {
        val DEFAULT_CATEGORIES = listOf(
            CategoryEntity(id = 1L, name = "Study", colorHex = "#7EA8C9"),
            CategoryEntity(id = 2L, name = "Coding", colorHex = "#9B8EC4"),
            CategoryEntity(id = 3L, name = "Reading", colorHex = "#E8997B"),
            CategoryEntity(id = 4L, name = "Personal", colorHex = "#7FA686")
        )

        fun build(context: Context): FocusFlowDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                FocusFlowDatabase::class.java,
                "focusflow.db"
            ).build()
        }
    }
}
