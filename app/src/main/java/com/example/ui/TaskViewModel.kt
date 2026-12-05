package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.DailyTask
import com.example.data.DateKeyUtils
import com.example.data.TaskCategory
import com.example.data.TaskDraft
import com.example.data.TaskPriority
import com.example.data.TaskRepository
import com.example.data.TimeBlock
import com.example.data.UserProfile
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class DayRhythmBar(
    val dateKey: String,
    val dayLabel: String,
    val dayNumber: String,
    val isToday: Boolean,
    val plannedCount: Int,
    val completedCount: Int
)

data class CategoryStat(
    val category: TaskCategory,
    val totalCount: Int,
    val completedCount: Int
)

data class DailyOverviewMetrics(
    val totalForDay: Int,
    val completedForDay: Int,
    val remainingMinutes: Long,
    val highPriorityPending: Int,
    val progressFraction: Float,
    val dailyGoal: Int
)

data class RhythmSnapshot(
    val sevenDayBars: List<DayRhythmBar>,
    val completedLastSevenDays: Int,
    val plannedLastSevenDays: Int,
    val completionRatePercent: Int,
    val currentStreakDays: Int,
    val overdueTasks: List<DailyTask>,
    val categoryStats: List<CategoryStat>,
    val totalAllTimeTasks: Int,
    val totalAllTimeCompleted: Int
)

data class TaskDashboardState(
    val selectedDateKey: String,
    val todayDateKey: String,
    val selectedCategory: TaskCategory?,
    val showCompleted: Boolean,
    val allTasks: List<DailyTask>,
    val filteredDayTasks: List<DailyTask>,
    val groupedDayTasks: Map<TimeBlock, List<DailyTask>>,
    val taskCountByDate: Map<String, Int>,
    val completedCountByDate: Map<String, Int>,
    val dailyMetrics: DailyOverviewMetrics,
    val rhythm: RhythmSnapshot,
    val profile: UserProfile?
)

class TaskViewModel(
    private val repository: TaskRepository,
    private val currentUserId: String,
    private val initialDisplayName: String
) : ViewModel() {

    private val _selectedDateKey = MutableStateFlow(DateKeyUtils.todayKey())
    val selectedDateKey: StateFlow<String> = _selectedDateKey.asStateFlow()

    private val _selectedCategory = MutableStateFlow<TaskCategory?>(null)
    val selectedCategory: StateFlow<TaskCategory?> = _selectedCategory.asStateFlow()

    private val _showCompleted = MutableStateFlow(true)
    val showCompleted: StateFlow<Boolean> = _showCompleted.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val rawTasksState: StateFlow<UiState<List<DailyTask>>> =
        repository.observeTasks(currentUserId)
            .map<List<DailyTask>, UiState<List<DailyTask>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing tasks", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "Failed to load daily tasks"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    private val profileFlow: StateFlow<UserProfile?> =
        repository.observeUserProfile(currentUserId)
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                Log.w(TAG, "Error observing user profile", firestoreError ?: error)
                emit(null)
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = null
            )

    val dashboardState: StateFlow<UiState<TaskDashboardState>> = combine(
        rawTasksState,
        profileFlow,
        _selectedDateKey,
        _selectedCategory,
        _showCompleted
    ) { tasksState, profile, dateKey, categoryFilter, showDone ->
        when (tasksState) {
            is UiState.Loading -> UiState.Loading
            is UiState.Error -> UiState.Error(tasksState.message)
            is UiState.Success -> {
                val allTasks = tasksState.data
                val todayKey = DateKeyUtils.todayKey()
                val dayTasks = allTasks.filter { it.dateKey == dateKey }
                val visibleDayTasks = dayTasks
                    .filter { task ->
                        (categoryFilter == null || task.categoryEnum == categoryFilter) &&
                            (showDone || !task.completed)
                    }
                    .sortedWith(taskComparator())

                val grouped = TimeBlock.entries
                    .associateWith { block ->
                        visibleDayTasks.filter { it.timeBlockEnum == block }
                    }
                    .filterValues { it.isNotEmpty() }

                val totalForDay = dayTasks.size
                val completedForDay = dayTasks.count { it.completed }
                val remainingMinutes = dayTasks
                    .filter { !it.completed }
                    .sumOf { it.durationMinutes }
                val highPriorityPending = dayTasks.count {
                    !it.completed && it.priorityEnum == TaskPriority.HIGH
                }
                val dailyGoal = (profile?.dailyGoal ?: 5L).toInt().coerceIn(1, 30)
                val progressDenominator = if (totalForDay > 0) totalForDay else dailyGoal
                val progressFraction = if (progressDenominator > 0) {
                    (completedForDay.toFloat() / progressDenominator.toFloat()).coerceIn(0f, 1f)
                } else {
                    0f
                }

                val taskCountByDate = allTasks.groupingBy { it.dateKey }.eachCount()
                val completedCountByDate = allTasks
                    .filter { it.completed }
                    .groupingBy { it.dateKey }
                    .eachCount()

                val rhythm = buildRhythmSnapshot(allTasks, todayKey)

                UiState.Success(
                    TaskDashboardState(
                        selectedDateKey = dateKey,
                        todayDateKey = todayKey,
                        selectedCategory = categoryFilter,
                        showCompleted = showDone,
                        allTasks = allTasks,
                        filteredDayTasks = visibleDayTasks,
                        groupedDayTasks = grouped,
                        taskCountByDate = taskCountByDate,
                        completedCountByDate = completedCountByDate,
                        dailyMetrics = DailyOverviewMetrics(
                            totalForDay = totalForDay,
                            completedForDay = completedForDay,
                            remainingMinutes = remainingMinutes,
                            highPriorityPending = highPriorityPending,
                            progressFraction = progressFraction,
                            dailyGoal = dailyGoal
                        ),
                        rhythm = rhythm,
                        profile = profile
                    )
                )
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading
    )

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(currentUserId, initialDisplayName)
        }
    }

    fun selectDate(dateKey: String) {
        if (DateKeyUtils.isValidDateKey(dateKey)) {
            _selectedDateKey.value = dateKey
        }
    }

    fun jumpToToday() {
        _selectedDateKey.value = DateKeyUtils.todayKey()
    }

    fun selectCategory(category: TaskCategory?) {
        _selectedCategory.value = category
    }

    fun toggleShowCompleted() {
        _showCompleted.value = !_showCompleted.value
    }

    fun consumeFeedback() {
        _feedbackMessage.value = null
    }

    fun saveTask(
        draft: TaskDraft,
        successMessage: String,
        onComplete: () -> Unit
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = if (draft.id.isNullOrBlank()) {
                repository.addTask(currentUserId, draft)
            } else {
                repository.updateTask(currentUserId, draft.id, draft)
            }
            _isSaving.value = false
            result.fold(
                onSuccess = {
                    _feedbackMessage.value = successMessage
                    onComplete()
                },
                onFailure = { err ->
                    _feedbackMessage.value = err.localizedMessage ?: "Could not save task."
                }
            )
        }
    }

    fun toggleTaskCompleted(task: DailyTask) {
        if (task.id.isBlank()) return
        viewModelScope.launch {
            val result = repository.toggleTaskCompleted(
                userId = currentUserId,
                taskId = task.id,
                completed = !task.completed
            )
            result.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "Could not update task."
            }
        }
    }

    fun moveTaskToToday(task: DailyTask, successMessage: String) {
        if (task.id.isBlank()) return
        val todayKey = DateKeyUtils.todayKey()
        viewModelScope.launch {
            val result = repository.rescheduleTask(
                userId = currentUserId,
                taskId = task.id,
                newDateKey = todayKey,
                timeBlock = task.timeBlockEnum,
                dueTime = task.dueTime
            )
            result.fold(
                onSuccess = { _feedbackMessage.value = successMessage },
                onFailure = { err ->
                    _feedbackMessage.value = err.localizedMessage ?: "Could not reschedule task."
                }
            )
        }
    }

    fun moveTaskToTomorrow(task: DailyTask, successMessage: String) {
        if (task.id.isBlank()) return
        val tomorrowKey = DateKeyUtils.addDays(DateKeyUtils.todayKey(), 1)
        viewModelScope.launch {
            val result = repository.rescheduleTask(
                userId = currentUserId,
                taskId = task.id,
                newDateKey = tomorrowKey,
                timeBlock = task.timeBlockEnum,
                dueTime = task.dueTime
            )
            result.fold(
                onSuccess = { _feedbackMessage.value = successMessage },
                onFailure = { err ->
                    _feedbackMessage.value = err.localizedMessage ?: "Could not reschedule task."
                }
            )
        }
    }

    fun deleteTask(taskId: String, successMessage: String, onComplete: () -> Unit = {}) {
        if (taskId.isBlank()) return
        viewModelScope.launch {
            val result = repository.deleteTask(currentUserId, taskId)
            result.fold(
                onSuccess = {
                    _feedbackMessage.value = successMessage
                    onComplete()
                },
                onFailure = { err ->
                    _feedbackMessage.value = err.localizedMessage ?: "Could not delete task."
                }
            )
        }
    }

    fun clearCompletedForSelectedDay(successMessage: String) {
        val currentState = (dashboardState.value as? UiState.Success)?.data ?: return
        val completedIds = currentState.allTasks
            .filter { it.dateKey == currentState.selectedDateKey && it.completed && it.id.isNotBlank() }
            .map { it.id }
        if (completedIds.isEmpty()) return
        viewModelScope.launch {
            val result = repository.clearCompletedTasks(currentUserId, completedIds)
            result.fold(
                onSuccess = { _feedbackMessage.value = successMessage },
                onFailure = { err ->
                    _feedbackMessage.value = err.localizedMessage ?: "Could not clear completed tasks."
                }
            )
        }
    }

    fun saveProfilePreferences(
        displayName: String,
        dailyGoal: Int,
        dailyIntention: String,
        successMessage: String
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.updateUserProfile(
                userId = currentUserId,
                displayName = displayName,
                dailyGoal = dailyGoal,
                dailyIntention = dailyIntention
            )
            _isSaving.value = false
            result.fold(
                onSuccess = { _feedbackMessage.value = successMessage },
                onFailure = { err ->
                    _feedbackMessage.value = err.localizedMessage ?: "Could not save preferences."
                }
            )
        }
    }

    private fun taskComparator(): Comparator<DailyTask> = Comparator { a, b ->
        val completedCmp = a.completed.compareTo(b.completed)
        if (completedCmp != 0) return@Comparator completedCmp

        val priorityCmp = a.priorityEnum.sortWeight.compareTo(b.priorityEnum.sortWeight)
        if (priorityCmp != 0) return@Comparator priorityCmp

        val timeA = a.dueTime ?: "99:99"
        val timeB = b.dueTime ?: "99:99"
        val timeCmp = timeA.compareTo(timeB)
        if (timeCmp != 0) return@Comparator timeCmp

        val createdA = a.createdAt ?: Timestamp(0, 0)
        val createdB = b.createdAt ?: Timestamp(0, 0)
        createdA.compareTo(createdB)
    }

    private fun buildRhythmSnapshot(
        allTasks: List<DailyTask>,
        todayKey: String
    ): RhythmSnapshot {
        val lastSevenDays = DateKeyUtils.buildLastSevenDays(todayKey)
        val tasksByDate = allTasks.groupBy { it.dateKey }
        val bars = lastSevenDays.map { day ->
            val items = tasksByDate[day.dateKey].orEmpty()
            DayRhythmBar(
                dateKey = day.dateKey,
                dayLabel = day.dayOfWeekShort,
                dayNumber = day.dayOfMonth,
                isToday = day.isToday,
                plannedCount = items.size,
                completedCount = items.count { it.completed }
            )
        }
        val completedLast7 = bars.sumOf { it.completedCount }
        val plannedLast7 = bars.sumOf { it.plannedCount }
        val ratePercent = if (plannedLast7 > 0) {
            ((completedLast7 * 100f) / plannedLast7).toInt().coerceIn(0, 100)
        } else {
            0
        }

        // Streak: consecutive days ending today (or yesterday if today not started yet) with >= 1 completed task
        val completedDates = allTasks
            .filter { it.completed }
            .map { it.dateKey }
            .toSet()
        var streak = 0
        var cursor = todayKey
        if (!completedDates.contains(cursor)) {
            cursor = DateKeyUtils.addDays(todayKey, -1)
        }
        while (completedDates.contains(cursor) && streak < 365) {
            streak++
            cursor = DateKeyUtils.addDays(cursor, -1)
        }

        val overdue = allTasks
            .filter { !it.completed && it.dateKey < todayKey }
            .sortedWith(compareBy<DailyTask> { it.dateKey }.thenBy { it.priorityEnum.sortWeight })

        val categoryStats = TaskCategory.entries.map { cat ->
            val catTasks = allTasks.filter { it.categoryEnum == cat }
            CategoryStat(
                category = cat,
                totalCount = catTasks.size,
                completedCount = catTasks.count { it.completed }
            )
        }.sortedByDescending { it.totalCount }

        return RhythmSnapshot(
            sevenDayBars = bars,
            completedLastSevenDays = completedLast7,
            plannedLastSevenDays = plannedLast7,
            completionRatePercent = ratePercent,
            currentStreakDays = streak,
            overdueTasks = overdue,
            categoryStats = categoryStats,
            totalAllTimeTasks = allTasks.size,
            totalAllTimeCompleted = allTasks.count { it.completed }
        )
    }

    private companion object {
        const val TAG = "TaskViewModel"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
