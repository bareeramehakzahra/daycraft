package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class TaskRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireAuthenticatedUid(expectedUserId: String): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        check(uid == expectedUserId) { "Signed-in user changed; refusing cross-user access." }
        return uid
    }

    private fun tasksCollection(userId: String) =
        db.collection("users").document(userId).collection("tasks")

    private fun profileDocument(userId: String) =
        db.collection("users").document(userId)

    fun observeTasks(userId: String): Flow<List<DailyTask>> = flow {
        val uid = requireAuthenticatedUid(userId)
        val path = "users/$uid/tasks"
        emitAll(
            tasksCollection(uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        DailyTask::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireAuthenticatedUid(userId)
        val path = "users/$uid"
        emitAll(
            profileDocument(uid)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            UserProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else {
                        null
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureUserProfile(userId: String, displayName: String): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireAuthenticatedUid(userId)
            val docRef = profileDocument(uid)
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val safeName = displayName.trim().ifBlank { "Planner" }.take(100)
                val payload = mapOf<String, Any>(
                    "userId" to uid,
                    "displayName" to safeName,
                    "dailyGoal" to 5L,
                    "dailyIntention" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateUserProfile(
        userId: String,
        displayName: String,
        dailyGoal: Int,
        dailyIntention: String
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireAuthenticatedUid(userId)
            val safeName = displayName.trim().ifBlank { "Planner" }.take(100)
            val safeGoal = dailyGoal.coerceIn(1, 30).toLong()
            val safeIntention = dailyIntention.trim().take(200)
            val docRef = profileDocument(uid)
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "displayName" to safeName,
                        "dailyGoal" to safeGoal,
                        "dailyIntention" to safeIntention,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "displayName" to safeName,
                        "dailyGoal" to safeGoal,
                        "dailyIntention" to safeIntention,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addTask(userId: String, draft: TaskDraft): Result<Unit> {
        var path = "users/$userId/tasks"
        return try {
            val uid = requireAuthenticatedUid(userId)
            val cleanTitle = draft.title.trim()
            require(cleanTitle.isNotEmpty() && cleanTitle.length <= 140) {
                "Task title must be between 1 and 140 characters."
            }
            val cleanNotes = draft.notes?.trim()?.takeIf { it.isNotEmpty() }?.take(500)
            require(DateKeyUtils.isValidDateKey(draft.dateKey)) {
                "Invalid date key format."
            }
            val cleanDueTime = draft.dueTime?.trim()?.takeIf { DateKeyUtils.isValidDueTime(it) }
            val safeDuration = draft.durationMinutes.coerceIn(5L, 480L)

            val docRef = tasksCollection(uid).document()
            path = docRef.path

            val rawPayload = mapOf<String, Any?>(
                "userId" to uid,
                "title" to cleanTitle,
                "notes" to cleanNotes,
                "dateKey" to draft.dateKey,
                "timeBlock" to draft.timeBlock.name,
                "dueTime" to cleanDueTime,
                "durationMinutes" to safeDuration,
                "priority" to draft.priority.name,
                "category" to draft.category.name,
                "completed" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            @Suppress("UNCHECKED_CAST")
            val payload = rawPayload.filterValues { it != null } as Map<String, Any>
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateTask(userId: String, taskId: String, draft: TaskDraft): Result<Unit> {
        val path = "users/$userId/tasks/$taskId"
        return try {
            val uid = requireAuthenticatedUid(userId)
            require(taskId.isNotBlank()) { "Task ID must not be blank." }
            val cleanTitle = draft.title.trim()
            require(cleanTitle.isNotEmpty() && cleanTitle.length <= 140) {
                "Task title must be between 1 and 140 characters."
            }
            val cleanNotes = draft.notes?.trim()?.takeIf { it.isNotEmpty() }?.take(500)
            require(DateKeyUtils.isValidDateKey(draft.dateKey)) {
                "Invalid date key format."
            }
            val cleanDueTime = draft.dueTime?.trim()?.takeIf { DateKeyUtils.isValidDueTime(it) }
            val safeDuration = draft.durationMinutes.coerceIn(5L, 480L)

            val updates = mapOf<String, Any>(
                "title" to cleanTitle,
                "notes" to (cleanNotes ?: FieldValue.delete()),
                "dateKey" to draft.dateKey,
                "timeBlock" to draft.timeBlock.name,
                "dueTime" to (cleanDueTime ?: FieldValue.delete()),
                "durationMinutes" to safeDuration,
                "priority" to draft.priority.name,
                "category" to draft.category.name,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            tasksCollection(uid).document(taskId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleTaskCompleted(
        userId: String,
        taskId: String,
        completed: Boolean
    ): Result<Unit> {
        val path = "users/$userId/tasks/$taskId"
        return try {
            val uid = requireAuthenticatedUid(userId)
            require(taskId.isNotBlank()) { "Task ID must not be blank." }
            val updates = mapOf<String, Any>(
                "completed" to completed,
                "completedAt" to if (completed) FieldValue.serverTimestamp() else FieldValue.delete(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            tasksCollection(uid).document(taskId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun rescheduleTask(
        userId: String,
        taskId: String,
        newDateKey: String,
        timeBlock: TimeBlock,
        dueTime: String?
    ): Result<Unit> {
        val path = "users/$userId/tasks/$taskId"
        return try {
            val uid = requireAuthenticatedUid(userId)
            require(taskId.isNotBlank()) { "Task ID must not be blank." }
            require(DateKeyUtils.isValidDateKey(newDateKey)) { "Invalid date key format." }
            val cleanDueTime = dueTime?.trim()?.takeIf { DateKeyUtils.isValidDueTime(it) }
            val updates = mapOf<String, Any>(
                "dateKey" to newDateKey,
                "timeBlock" to timeBlock.name,
                "dueTime" to (cleanDueTime ?: FieldValue.delete()),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            tasksCollection(uid).document(taskId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteTask(userId: String, taskId: String): Result<Unit> {
        val path = "users/$userId/tasks/$taskId"
        return try {
            val uid = requireAuthenticatedUid(userId)
            require(taskId.isNotBlank()) { "Task ID must not be blank." }
            tasksCollection(uid).document(taskId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun clearCompletedTasks(userId: String, taskIds: List<String>): Result<Unit> {
        val path = "users/$userId/tasks"
        return try {
            val uid = requireAuthenticatedUid(userId)
            if (taskIds.isEmpty()) return Result.success(Unit)
            val col = tasksCollection(uid)
            taskIds.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.filter { it.isNotBlank() }.forEach { taskId ->
                    batch.delete(col.document(taskId))
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
