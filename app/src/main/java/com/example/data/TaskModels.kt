package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class TimeBlock(val sortOrder: Int) {
    MORNING(0),
    AFTERNOON(1),
    EVENING(2),
    ANYTIME(3);

    companion object {
        fun fromName(raw: String?): TimeBlock =
            entries.firstOrNull { it.name == raw } ?: ANYTIME
    }
}

enum class TaskPriority(val sortWeight: Int) {
    HIGH(0),
    MEDIUM(1),
    LOW(2);

    companion object {
        fun fromName(raw: String?): TaskPriority =
            entries.firstOrNull { it.name == raw } ?: MEDIUM
    }
}

enum class TaskCategory {
    WORK,
    PERSONAL,
    HEALTH,
    ERRANDS,
    FOCUS;

    companion object {
        fun fromName(raw: String?): TaskCategory =
            entries.firstOrNull { it.name == raw } ?: PERSONAL
    }
}

@Keep
@IgnoreExtraProperties
data class DailyTask(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val notes: String? = null,
    val dateKey: String = "",
    val timeBlock: String = TimeBlock.MORNING.name,
    val dueTime: String? = null,
    val durationMinutes: Long = 30L,
    val priority: String = TaskPriority.MEDIUM.name,
    val category: String = TaskCategory.WORK.name,
    val completed: Boolean = false,
    val completedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val timeBlockEnum: TimeBlock
        get() = TimeBlock.fromName(timeBlock)

    val priorityEnum: TaskPriority
        get() = TaskPriority.fromName(priority)

    val categoryEnum: TaskCategory
        get() = TaskCategory.fromName(category)
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val dailyGoal: Long = 5L,
    val dailyIntention: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class TaskDraft(
    val id: String? = null,
    val title: String,
    val notes: String?,
    val dateKey: String,
    val timeBlock: TimeBlock,
    val dueTime: String?,
    val durationMinutes: Long,
    val priority: TaskPriority,
    val category: TaskCategory
)
