package com.example.focusflow.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import java.time.LocalDate

enum class TaskPriority(val label: String, val sortOrder: Int) {
    HIGH("High", 0),
    MEDIUM("Medium", 1),
    LOW("Low", 2)
}

enum class TimerMode {
    POMODORO,
    STOPWATCH
}

enum class SessionStatus {
    COMPLETED,
    ABANDONED
}

object WeekdayMask {
    const val MONDAY = 1 shl 0
    const val TUESDAY = 1 shl 1
    const val WEDNESDAY = 1 shl 2
    const val THURSDAY = 1 shl 3
    const val FRIDAY = 1 shl 4
    const val SATURDAY = 1 shl 5
    const val SUNDAY = 1 shl 6
    const val EVERY_DAY = MONDAY or TUESDAY or WEDNESDAY or THURSDAY or FRIDAY or SATURDAY or SUNDAY

    fun bitForDayOfWeek(dayOfWeekValue: Int): Int = 1 shl (dayOfWeekValue - 1)

    fun matches(mask: Int, date: LocalDate): Boolean {
        if (mask == 0) return false
        return (mask and bitForDayOfWeek(date.dayOfWeek.value)) != 0
    }

    fun formatShort(mask: Int): String {
        if (mask == EVERY_DAY) return "Every day"
        val labels = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
        val selected = labels.filterIndexed { index, _ -> (mask and (1 shl index)) != 0 }
        return if (selected.isEmpty()) "Custom" else selected.joinToString(", ")
    }
}

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val name: String,
    val colorHex: String
)

@Entity(
    tableName = "tasks",
    indices = [
        Index(value = ["dateEpochDay"]),
        Index(value = ["categoryId"]),
        Index(value = ["recurringTemplateId"]),
        Index(value = ["carriedFromTaskId"])
    ]
)
data class TaskEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val title: String,
    val dateEpochDay: Long,
    val isCompleted: Boolean = false,
    val priority: TaskPriority = TaskPriority.MEDIUM,
    val categoryId: Long,
    val isRecurring: Boolean = false,
    val repeatDaysMask: Int = 0,
    val estimatedPomodoros: Int = 1,
    val completedPomodoros: Int = 0,
    val recurringTemplateId: Long? = null,
    val carriedFromTaskId: Long? = null
)

@Entity(
    tableName = "subtasks",
    foreignKeys = [
        ForeignKey(
            entity = TaskEntity::class,
            parentColumns = ["id"],
            childColumns = ["taskId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["taskId"])]
)
data class SubtaskEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val taskId: Long,
    val title: String,
    val isCompleted: Boolean = false
)

@Entity(tableName = "daily_task_stats")
data class DailyTaskStatEntity(
    @PrimaryKey
    val dateEpochDay: Long,
    val totalTasks: Int,
    val completedTasks: Int,
    val completionPercent: Float
)

@Entity(
    tableName = "pomodoro_sessions",
    indices = [
        Index(value = ["taskId"]),
        Index(value = ["categoryId"]),
        Index(value = ["startedAtMillis"]),
        Index(value = ["status"])
    ]
)
data class PomodoroSessionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val taskId: Long? = null,
    val categoryId: Long? = null,
    val mode: TimerMode,
    val durationSeconds: Long,
    val status: SessionStatus,
    val startedAtMillis: Long,
    val endedAtMillis: Long
)

data class TaskWithDetails(
    @Embedded val task: TaskEntity,
    @Relation(
        parentColumn = "categoryId",
        entityColumn = "id"
    )
    val category: CategoryEntity?,
    @Relation(
        parentColumn = "id",
        entityColumn = "taskId"
    )
    val subtasks: List<SubtaskEntity>
)
