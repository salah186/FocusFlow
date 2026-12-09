package com.example.focusflow.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories ORDER BY id ASC")
    fun observeAll(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories ORDER BY id ASC")
    suspend fun getAll(): List<CategoryEntity>

    @Query("SELECT COUNT(*) FROM categories")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(categories: List<CategoryEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(category: CategoryEntity): Long

    @Query("DELETE FROM categories")
    suspend fun deleteAll()
}

@Dao
interface TaskDao {
    @Transaction
    @Query("SELECT * FROM tasks WHERE dateEpochDay = :epochDay ORDER BY isCompleted ASC, id DESC")
    fun observeTasksForDate(epochDay: Long): Flow<List<TaskWithDetails>>

    @Transaction
    @Query("SELECT * FROM tasks WHERE dateEpochDay = :epochDay ORDER BY id ASC")
    suspend fun getTasksWithDetailsForDate(epochDay: Long): List<TaskWithDetails>

    @Query("SELECT * FROM tasks WHERE dateEpochDay = :epochDay")
    suspend fun getTasksForDate(epochDay: Long): List<TaskEntity>

    @Query("SELECT * FROM tasks ORDER BY dateEpochDay ASC, id ASC")
    suspend fun getAllTasks(): List<TaskEntity>

    @Query("SELECT * FROM tasks WHERE id = :taskId LIMIT 1")
    suspend fun getTaskById(taskId: Long): TaskEntity?

    @Transaction
    @Query("SELECT * FROM tasks WHERE id = :taskId LIMIT 1")
    suspend fun getTaskWithDetailsById(taskId: Long): TaskWithDetails?

    @Transaction
    @Query(
        """
        SELECT * FROM tasks
        WHERE dateEpochDay = :yesterdayEpochDay
          AND isCompleted = 0
          AND id NOT IN (
              SELECT carriedFromTaskId FROM tasks
              WHERE dateEpochDay = :todayEpochDay AND carriedFromTaskId IS NOT NULL
          )
        ORDER BY id ASC
        """
    )
    fun observeUncarriedIncompleteTasks(
        yesterdayEpochDay: Long,
        todayEpochDay: Long
    ): Flow<List<TaskWithDetails>>

    @Transaction
    @Query(
        """
        SELECT * FROM tasks
        WHERE dateEpochDay = :yesterdayEpochDay
          AND isCompleted = 0
          AND id NOT IN (
              SELECT carriedFromTaskId FROM tasks
              WHERE dateEpochDay = :todayEpochDay AND carriedFromTaskId IS NOT NULL
          )
        ORDER BY id ASC
        """
    )
    suspend fun getUncarriedIncompleteTasks(
        yesterdayEpochDay: Long,
        todayEpochDay: Long
    ): List<TaskWithDetails>

    @Transaction
    @Query("SELECT * FROM tasks WHERE (isRecurring = 1 OR recurringTemplateId IS NOT NULL) AND dateEpochDay <= :todayEpochDay ORDER BY dateEpochDay ASC, id ASC")
    suspend fun getRecurringChainTasksUpTo(todayEpochDay: Long): List<TaskWithDetails>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(task: TaskEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(tasks: List<TaskEntity>)

    @Update
    suspend fun update(task: TaskEntity)

    @Query("UPDATE tasks SET isCompleted = :isCompleted WHERE id = :taskId")
    suspend fun updateCompleted(taskId: Long, isCompleted: Boolean)

    @Query("UPDATE tasks SET completedPomodoros = completedPomodoros + 1 WHERE id = :taskId")
    suspend fun incrementCompletedPomodoros(taskId: Long)

    @Query("UPDATE tasks SET isRecurring = 0 WHERE id = :rootId OR recurringTemplateId = :rootId")
    suspend fun stopRecurrenceForChain(rootId: Long)

    @Query("DELETE FROM tasks WHERE id = :taskId")
    suspend fun deleteById(taskId: Long)

    @Query("DELETE FROM tasks")
    suspend fun deleteAll()
}

@Dao
interface SubtaskDao {
    @Query("SELECT * FROM subtasks ORDER BY id ASC")
    suspend fun getAll(): List<SubtaskEntity>

    @Query("SELECT * FROM subtasks WHERE taskId = :taskId ORDER BY id ASC")
    suspend fun getForTask(taskId: Long): List<SubtaskEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(subtask: SubtaskEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(subtasks: List<SubtaskEntity>)

    @Query("UPDATE subtasks SET isCompleted = :isCompleted WHERE id = :subtaskId")
    suspend fun updateCompleted(subtaskId: Long, isCompleted: Boolean)

    @Query("DELETE FROM subtasks WHERE taskId = :taskId")
    suspend fun deleteByTaskId(taskId: Long)

    @Query("DELETE FROM subtasks")
    suspend fun deleteAll()
}

@Dao
interface DailyTaskStatDao {
    @Query("SELECT * FROM daily_task_stats WHERE dateEpochDay BETWEEN :startEpochDay AND :endEpochDay ORDER BY dateEpochDay ASC")
    fun observeBetween(startEpochDay: Long, endEpochDay: Long): Flow<List<DailyTaskStatEntity>>

    @Query("SELECT * FROM daily_task_stats ORDER BY dateEpochDay ASC")
    fun observeAll(): Flow<List<DailyTaskStatEntity>>

    @Query("SELECT * FROM daily_task_stats ORDER BY dateEpochDay ASC")
    suspend fun getAll(): List<DailyTaskStatEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(stat: DailyTaskStatEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(stats: List<DailyTaskStatEntity>)

    @Query("DELETE FROM daily_task_stats")
    suspend fun deleteAll()
}

@Dao
interface PomodoroSessionDao {
    @Query("SELECT * FROM pomodoro_sessions WHERE startedAtMillis >= :startMillis AND startedAtMillis <= :endMillis ORDER BY startedAtMillis ASC")
    fun observeBetween(startMillis: Long, endMillis: Long): Flow<List<PomodoroSessionEntity>>

    @Query("SELECT * FROM pomodoro_sessions ORDER BY startedAtMillis ASC")
    fun observeAll(): Flow<List<PomodoroSessionEntity>>

    @Query("SELECT * FROM pomodoro_sessions ORDER BY startedAtMillis ASC")
    suspend fun getAll(): List<PomodoroSessionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(session: PomodoroSessionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(sessions: List<PomodoroSessionEntity>)

    @Query("DELETE FROM pomodoro_sessions")
    suspend fun deleteAll()
}
