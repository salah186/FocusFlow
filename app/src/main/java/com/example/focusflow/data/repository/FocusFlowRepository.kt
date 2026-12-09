package com.example.focusflow.data.repository

import androidx.room.withTransaction
import com.example.focusflow.data.local.CategoryEntity
import com.example.focusflow.data.local.DailyTaskStatEntity
import com.example.focusflow.data.local.FocusFlowDatabase
import com.example.focusflow.data.local.PomodoroSessionEntity
import com.example.focusflow.data.local.PreferencesManager
import com.example.focusflow.data.local.SessionStatus
import com.example.focusflow.data.local.SubtaskEntity
import com.example.focusflow.data.local.TaskEntity
import com.example.focusflow.data.local.TaskPriority
import com.example.focusflow.data.local.TaskWithDetails
import com.example.focusflow.data.local.TimerMode
import com.example.focusflow.data.local.UserPreferences
import com.example.focusflow.data.local.WeekdayMask
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

data class SubtaskDraft(
    val id: Long = 0L,
    val title: String,
    val isCompleted: Boolean = false
)

class FocusFlowRepository(
    private val database: FocusFlowDatabase,
    private val preferencesManager: PreferencesManager
) {
    private val categoryDao = database.categoryDao()
    private val taskDao = database.taskDao()
    private val subtaskDao = database.subtaskDao()
    private val dailyTaskStatDao = database.dailyTaskStatDao()
    private val pomodoroSessionDao = database.pomodoroSessionDao()

    private val syncMutex = Mutex()

    val userPreferences: Flow<UserPreferences> = preferencesManager.userPreferences

    fun observeCategories(): Flow<List<CategoryEntity>> = categoryDao.observeAll()

    suspend fun getCategories(): List<CategoryEntity> {
        ensureSeededCategories()
        return categoryDao.getAll()
    }

    fun observeTasksForDate(epochDay: Long): Flow<List<TaskWithDetails>> =
        taskDao.observeTasksForDate(epochDay)

    fun observeUncarriedIncompleteTasks(todayEpochDay: Long): Flow<List<TaskWithDetails>> =
        taskDao.observeUncarriedIncompleteTasks(
            yesterdayEpochDay = todayEpochDay - 1L,
            todayEpochDay = todayEpochDay
        )

    fun observeAllDailyStats(): Flow<List<DailyTaskStatEntity>> =
        dailyTaskStatDao.observeAll()

    fun observeAllSessions(): Flow<List<PomodoroSessionEntity>> =
        pomodoroSessionDao.observeAll()

    suspend fun getTaskWithDetails(taskId: Long): TaskWithDetails? =
        taskDao.getTaskWithDetailsById(taskId)

    suspend fun ensureSeededCategories() {
        syncMutex.withLock {
            if (categoryDao.count() == 0) {
                categoryDao.insertAll(FocusFlowDatabase.DEFAULT_CATEGORIES)
            }
        }
    }

    suspend fun syncDayState(todayEpochDay: Long) {
        ensureSeededCategories()
        val todayDate = LocalDate.ofEpochDay(todayEpochDay)
        database.withTransaction {
            val todayTasks = taskDao.getTasksForDate(todayEpochDay)
            val existingTemplateIdsToday = todayTasks.mapNotNull { it.recurringTemplateId ?: it.id }.toSet()

            val chainTasks = taskDao.getRecurringChainTasksUpTo(todayEpochDay)
            val groupedByChain = chainTasks.groupBy { it.task.recurringTemplateId ?: it.task.id }

            var materializedAny = false
            for ((chainRootId, occurrences) in groupedByChain) {
                val latest = occurrences.maxByOrNull { it.task.dateEpochDay } ?: continue
                val latestTask = latest.task
                if (!latestTask.isRecurring) continue
                if (latestTask.dateEpochDay >= todayEpochDay) continue
                if (chainRootId in existingTemplateIdsToday) continue
                if (!WeekdayMask.matches(latestTask.repeatDaysMask, todayDate)) continue

                val newTaskId = taskDao.insert(
                    TaskEntity(
                        title = latestTask.title,
                        dateEpochDay = todayEpochDay,
                        isCompleted = false,
                        priority = latestTask.priority,
                        categoryId = latestTask.categoryId,
                        isRecurring = true,
                        repeatDaysMask = latestTask.repeatDaysMask,
                        estimatedPomodoros = latestTask.estimatedPomodoros,
                        completedPomodoros = 0,
                        recurringTemplateId = chainRootId,
                        carriedFromTaskId = null
                    )
                )
                if (latest.subtasks.isNotEmpty()) {
                    subtaskDao.insertAll(
                        latest.subtasks.map { sub ->
                            SubtaskEntity(
                                taskId = newTaskId,
                                title = sub.title,
                                isCompleted = false
                            )
                        }
                    )
                }
                materializedAny = true
            }

            if (materializedAny || todayTasks.isNotEmpty()) {
                recalculateDailyStat(todayEpochDay)
            }
        }
    }

    suspend fun carryOverYesterdayTasks(todayEpochDay: Long) {
        database.withTransaction {
            val yesterday = todayEpochDay - 1L
            val uncarried = taskDao.getUncarriedIncompleteTasks(yesterday, todayEpochDay)
            if (uncarried.isEmpty()) return@withTransaction

            for (item in uncarried) {
                val orig = item.task
                val newTaskId = taskDao.insert(
                    TaskEntity(
                        title = orig.title,
                        dateEpochDay = todayEpochDay,
                        isCompleted = false,
                        priority = orig.priority,
                        categoryId = orig.categoryId,
                        isRecurring = false,
                        repeatDaysMask = 0,
                        estimatedPomodoros = orig.estimatedPomodoros,
                        completedPomodoros = 0,
                        recurringTemplateId = null,
                        carriedFromTaskId = orig.id
                    )
                )
                if (item.subtasks.isNotEmpty()) {
                    subtaskDao.insertAll(
                        item.subtasks.map { sub ->
                            SubtaskEntity(
                                taskId = newTaskId,
                                title = sub.title,
                                isCompleted = false
                            )
                        }
                    )
                }
            }
            // Only updates today's stat; yesterday's DailyTaskStatEntity remains untouched & locked.
            recalculateDailyStat(todayEpochDay)
        }
    }

    suspend fun dismissCarryOverForDay(todayEpochDay: Long) {
        preferencesManager.setDismissedCarryOverEpochDay(todayEpochDay)
    }

    suspend fun saveTask(
        editingTaskId: Long?,
        title: String,
        dateEpochDay: Long,
        priority: TaskPriority,
        categoryId: Long,
        isRecurring: Boolean,
        repeatDaysMask: Int,
        estimatedPomodoros: Int,
        subtasks: List<SubtaskDraft>
    ) {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return
        val normalizedMask = if (isRecurring) {
            if (repeatDaysMask == 0) WeekdayMask.EVERY_DAY else repeatDaysMask
        } else {
            0
        }

        database.withTransaction {
            val targetTaskId: Long
            if (editingTaskId == null) {
                val insertedId = taskDao.insert(
                    TaskEntity(
                        title = cleanTitle,
                        dateEpochDay = dateEpochDay,
                        isCompleted = false,
                        priority = priority,
                        categoryId = categoryId,
                        isRecurring = isRecurring,
                        repeatDaysMask = normalizedMask,
                        estimatedPomodoros = estimatedPomodoros.coerceIn(0, 20),
                        completedPomodoros = 0
                    )
                )
                targetTaskId = insertedId
            } else {
                val existing = taskDao.getTaskById(editingTaskId)
                if (existing != null) {
                    val rootId = existing.recurringTemplateId ?: existing.id
                    if (existing.isRecurring && !isRecurring) {
                        taskDao.stopRecurrenceForChain(rootId)
                    }
                    taskDao.update(
                        existing.copy(
                            title = cleanTitle,
                            priority = priority,
                            categoryId = categoryId,
                            isRecurring = isRecurring,
                            repeatDaysMask = normalizedMask,
                            estimatedPomodoros = estimatedPomodoros.coerceIn(0, 20)
                        )
                    )
                    targetTaskId = existing.id
                } else {
                    targetTaskId = taskDao.insert(
                        TaskEntity(
                            title = cleanTitle,
                            dateEpochDay = dateEpochDay,
                            isCompleted = false,
                            priority = priority,
                            categoryId = categoryId,
                            isRecurring = isRecurring,
                            repeatDaysMask = normalizedMask,
                            estimatedPomodoros = estimatedPomodoros.coerceIn(0, 20)
                        )
                    )
                }
            }

            subtaskDao.deleteByTaskId(targetTaskId)
            val validSubtasks = subtasks
                .map { it.copy(title = it.title.trim()) }
                .filter { it.title.isNotEmpty() }
            if (validSubtasks.isNotEmpty()) {
                subtaskDao.insertAll(
                    validSubtasks.map { draft ->
                        SubtaskEntity(
                            taskId = targetTaskId,
                            title = draft.title,
                            isCompleted = draft.isCompleted
                        )
                    }
                )
            }

            recalculateDailyStat(dateEpochDay)
        }
    }

    suspend fun toggleTaskCompleted(taskId: Long, isCompleted: Boolean) {
        database.withTransaction {
            val task = taskDao.getTaskById(taskId) ?: return@withTransaction
            taskDao.updateCompleted(taskId, isCompleted)
            recalculateDailyStat(task.dateEpochDay)
        }
    }

    suspend fun toggleSubtaskCompleted(subtaskId: Long, isCompleted: Boolean) {
        subtaskDao.updateCompleted(subtaskId, isCompleted)
    }

    suspend fun deleteTask(taskId: Long) {
        database.withTransaction {
            val task = taskDao.getTaskById(taskId) ?: return@withTransaction
            if (task.isRecurring) {
                val rootId = task.recurringTemplateId ?: task.id
                taskDao.stopRecurrenceForChain(rootId)
            }
            taskDao.deleteById(taskId)
            recalculateDailyStat(task.dateEpochDay)
        }
    }

    private suspend fun recalculateDailyStat(epochDay: Long) {
        val tasks = taskDao.getTasksForDate(epochDay)
        val total = tasks.size
        val completed = tasks.count { it.isCompleted }
        val percent = if (total == 0) 0f else (completed * 100f) / total.toFloat()
        dailyTaskStatDao.upsert(
            DailyTaskStatEntity(
                dateEpochDay = epochDay,
                totalTasks = total,
                completedTasks = completed,
                completionPercent = percent
            )
        )
    }

    suspend fun logFocusSession(
        taskId: Long?,
        categoryId: Long?,
        mode: TimerMode,
        durationSeconds: Long,
        status: SessionStatus,
        startedAtMillis: Long,
        endedAtMillis: Long
    ) {
        val safeDuration = durationSeconds.coerceAtLeast(1L)
        database.withTransaction {
            val resolvedCategoryId = categoryId ?: taskId?.let { taskDao.getTaskById(it)?.categoryId }
            pomodoroSessionDao.insert(
                PomodoroSessionEntity(
                    taskId = taskId,
                    categoryId = resolvedCategoryId,
                    mode = mode,
                    durationSeconds = safeDuration,
                    status = status,
                    startedAtMillis = startedAtMillis,
                    endedAtMillis = endedAtMillis
                )
            )
            if (status == SessionStatus.COMPLETED && taskId != null) {
                taskDao.incrementCompletedPomodoros(taskId)
            }
        }
    }

    suspend fun setSelectedThemeKey(themeKey: String) =
        preferencesManager.setSelectedThemeKey(themeKey)

    suspend fun setDefaultFocusMinutes(minutes: Int) =
        preferencesManager.setDefaultFocusMinutes(minutes)

    suspend fun setDefaultRestMinutes(minutes: Int) =
        preferencesManager.setDefaultRestMinutes(minutes)

    suspend fun setAllowOvertime(allow: Boolean) =
        preferencesManager.setAllowOvertime(allow)

    suspend fun exportJsonBackup(): String {
        ensureSeededCategories()
        val categories = categoryDao.getAll()
        val tasks = taskDao.getAllTasks()
        val subtasks = subtaskDao.getAll()
        val dailyStats = dailyTaskStatDao.getAll()
        val sessions = pomodoroSessionDao.getAll()
        val prefs = preferencesManager.getUserPreferencesSnapshot()

        val root = JSONObject().apply {
            put("version", 1)
            put("exportedAtMillis", System.currentTimeMillis())
            put("preferences", JSONObject().apply {
                put("selectedThemeKey", prefs.selectedThemeKey)
                put("defaultFocusMinutes", prefs.defaultFocusMinutes)
                put("defaultRestMinutes", prefs.defaultRestMinutes)
                put("allowOvertime", prefs.allowOvertime)
            })
            put("categories", JSONArray().apply {
                categories.forEach { cat ->
                    put(JSONObject().apply {
                        put("id", cat.id)
                        put("name", cat.name)
                        put("colorHex", cat.colorHex)
                    })
                }
            })
            put("tasks", JSONArray().apply {
                tasks.forEach { task ->
                    put(JSONObject().apply {
                        put("id", task.id)
                        put("title", task.title)
                        put("dateEpochDay", task.dateEpochDay)
                        put("isCompleted", task.isCompleted)
                        put("priority", task.priority.name)
                        put("categoryId", task.categoryId)
                        put("isRecurring", task.isRecurring)
                        put("repeatDaysMask", task.repeatDaysMask)
                        put("estimatedPomodoros", task.estimatedPomodoros)
                        put("completedPomodoros", task.completedPomodoros)
                        put("recurringTemplateId", task.recurringTemplateId ?: JSONObject.NULL)
                        put("carriedFromTaskId", task.carriedFromTaskId ?: JSONObject.NULL)
                    })
                }
            })
            put("subtasks", JSONArray().apply {
                subtasks.forEach { sub ->
                    put(JSONObject().apply {
                        put("id", sub.id)
                        put("taskId", sub.taskId)
                        put("title", sub.title)
                        put("isCompleted", sub.isCompleted)
                    })
                }
            })
            put("dailyTaskStats", JSONArray().apply {
                dailyStats.forEach { stat ->
                    put(JSONObject().apply {
                        put("dateEpochDay", stat.dateEpochDay)
                        put("totalTasks", stat.totalTasks)
                        put("completedTasks", stat.completedTasks)
                        put("completionPercent", stat.completionPercent.toDouble())
                    })
                }
            })
            put("pomodoroSessions", JSONArray().apply {
                sessions.forEach { s ->
                    put(JSONObject().apply {
                        put("id", s.id)
                        put("taskId", s.taskId ?: JSONObject.NULL)
                        put("categoryId", s.categoryId ?: JSONObject.NULL)
                        put("mode", s.mode.name)
                        put("durationSeconds", s.durationSeconds)
                        put("status", s.status.name)
                        put("startedAtMillis", s.startedAtMillis)
                        put("endedAtMillis", s.endedAtMillis)
                    })
                }
            })
        }
        return root.toString(2)
    }

    suspend fun importJsonBackup(jsonString: String) {
        val root = JSONObject(jsonString)

        val categoriesList = mutableListOf<CategoryEntity>()
        val categoriesArr = root.optJSONArray("categories") ?: JSONArray()
        for (i in 0 until categoriesArr.length()) {
            val obj = categoriesArr.getJSONObject(i)
            categoriesList.add(
                CategoryEntity(
                    id = obj.getLong("id"),
                    name = obj.getString("name"),
                    colorHex = obj.getString("colorHex")
                )
            )
        }

        val tasksList = mutableListOf<TaskEntity>()
        val tasksArr = root.optJSONArray("tasks") ?: JSONArray()
        for (i in 0 until tasksArr.length()) {
            val obj = tasksArr.getJSONObject(i)
            tasksList.add(
                TaskEntity(
                    id = obj.getLong("id"),
                    title = obj.getString("title"),
                    dateEpochDay = obj.getLong("dateEpochDay"),
                    isCompleted = obj.getBoolean("isCompleted"),
                    priority = runCatching { TaskPriority.valueOf(obj.getString("priority")) }
                        .getOrDefault(TaskPriority.MEDIUM),
                    categoryId = obj.getLong("categoryId"),
                    isRecurring = obj.optBoolean("isRecurring", false),
                    repeatDaysMask = obj.optInt("repeatDaysMask", 0),
                    estimatedPomodoros = obj.optInt("estimatedPomodoros", 1),
                    completedPomodoros = obj.optInt("completedPomodoros", 0),
                    recurringTemplateId = if (obj.isNull("recurringTemplateId")) null else obj.optLong("recurringTemplateId"),
                    carriedFromTaskId = if (obj.isNull("carriedFromTaskId")) null else obj.optLong("carriedFromTaskId")
                )
            )
        }

        val subtasksList = mutableListOf<SubtaskEntity>()
        val subtasksArr = root.optJSONArray("subtasks") ?: JSONArray()
        for (i in 0 until subtasksArr.length()) {
            val obj = subtasksArr.getJSONObject(i)
            subtasksList.add(
                SubtaskEntity(
                    id = obj.getLong("id"),
                    taskId = obj.getLong("taskId"),
                    title = obj.getString("title"),
                    isCompleted = obj.getBoolean("isCompleted")
                )
            )
        }

        val statsList = mutableListOf<DailyTaskStatEntity>()
        val statsArr = root.optJSONArray("dailyTaskStats") ?: JSONArray()
        for (i in 0 until statsArr.length()) {
            val obj = statsArr.getJSONObject(i)
            statsList.add(
                DailyTaskStatEntity(
                    dateEpochDay = obj.getLong("dateEpochDay"),
                    totalTasks = obj.getInt("totalTasks"),
                    completedTasks = obj.getInt("completedTasks"),
                    completionPercent = obj.getDouble("completionPercent").toFloat()
                )
            )
        }

        val sessionsList = mutableListOf<PomodoroSessionEntity>()
        val sessionsArr = root.optJSONArray("pomodoroSessions") ?: JSONArray()
        for (i in 0 until sessionsArr.length()) {
            val obj = sessionsArr.getJSONObject(i)
            sessionsList.add(
                PomodoroSessionEntity(
                    id = obj.getLong("id"),
                    taskId = if (obj.isNull("taskId")) null else obj.optLong("taskId"),
                    categoryId = if (obj.isNull("categoryId")) null else obj.optLong("categoryId"),
                    mode = runCatching { TimerMode.valueOf(obj.getString("mode")) }
                        .getOrDefault(TimerMode.POMODORO),
                    durationSeconds = obj.getLong("durationSeconds"),
                    status = runCatching { SessionStatus.valueOf(obj.getString("status")) }
                        .getOrDefault(SessionStatus.COMPLETED),
                    startedAtMillis = obj.getLong("startedAtMillis"),
                    endedAtMillis = obj.getLong("endedAtMillis")
                )
            )
        }

        database.withTransaction {
            subtaskDao.deleteAll()
            taskDao.deleteAll()
            categoryDao.deleteAll()
            dailyTaskStatDao.deleteAll()
            pomodoroSessionDao.deleteAll()

            if (categoriesList.isNotEmpty()) {
                categoryDao.insertAll(categoriesList)
            } else {
                categoryDao.insertAll(FocusFlowDatabase.DEFAULT_CATEGORIES)
            }
            if (tasksList.isNotEmpty()) taskDao.insertAll(tasksList)
            if (subtasksList.isNotEmpty()) subtaskDao.insertAll(subtasksList)
            if (statsList.isNotEmpty()) dailyTaskStatDao.insertAll(statsList)
            if (sessionsList.isNotEmpty()) pomodoroSessionDao.insertAll(sessionsList)
        }

        val prefsObj = root.optJSONObject("preferences")
        if (prefsObj != null) {
            preferencesManager.restoreAllPreferences(
                selectedThemeKey = prefsObj.optString("selectedThemeKey", UserPreferences.DEFAULT_THEME_KEY),
                defaultFocusMinutes = prefsObj.optInt("defaultFocusMinutes", UserPreferences.DEFAULT_FOCUS_MINUTES),
                defaultRestMinutes = prefsObj.optInt("defaultRestMinutes", UserPreferences.DEFAULT_REST_MINUTES),
                allowOvertime = prefsObj.optBoolean("allowOvertime", UserPreferences.DEFAULT_ALLOW_OVERTIME)
            )
        }
    }

    suspend fun exportCsvReport(): String {
        val categories = categoryDao.getAll().associateBy { it.id }
        val tasks = taskDao.getAllTasks()
        val sessions = pomodoroSessionDao.getAll().filter { it.status == SessionStatus.COMPLETED }
        val zone = ZoneId.systemDefault()
        val timeFormatter = DateTimeFormatter.ISO_LOCAL_DATE_TIME

        val sb = StringBuilder()
        sb.appendLine("# TASKS")
        sb.appendLine("id,date,title,completed,priority,category,is_recurring,estimated_pomodoros,completed_pomodoros")
        for (t in tasks) {
            val dateStr = LocalDate.ofEpochDay(t.dateEpochDay).toString()
            val categoryName = categories[t.categoryId]?.name ?: "Uncategorized"
            sb.appendLine(
                listOf(
                    t.id.toString(),
                    csvEscape(dateStr),
                    csvEscape(t.title),
                    t.isCompleted.toString(),
                    t.priority.name,
                    csvEscape(categoryName),
                    t.isRecurring.toString(),
                    t.estimatedPomodoros.toString(),
                    t.completedPomodoros.toString()
                ).joinToString(",")
            )
        }

        sb.appendLine()
        sb.appendLine("# COMPLETED FOCUS SESSIONS")
        sb.appendLine("id,mode,category,task_id,duration_seconds,started_at,ended_at")
        for (s in sessions) {
            val categoryName = s.categoryId?.let { categories[it]?.name } ?: "Uncategorized"
            val startedStr = Instant.ofEpochMilli(s.startedAtMillis).atZone(zone).toLocalDateTime().format(timeFormatter)
            val endedStr = Instant.ofEpochMilli(s.endedAtMillis).atZone(zone).toLocalDateTime().format(timeFormatter)
            sb.appendLine(
                listOf(
                    s.id.toString(),
                    s.mode.name,
                    csvEscape(categoryName),
                    s.taskId?.toString() ?: "",
                    s.durationSeconds.toString(),
                    csvEscape(startedStr),
                    csvEscape(endedStr)
                ).joinToString(",")
            )
        }
        return sb.toString()
    }

    private fun csvEscape(value: String): String {
        val escaped = value.replace("\"", "\"\"")
        return "\"$escaped\""
    }
}
