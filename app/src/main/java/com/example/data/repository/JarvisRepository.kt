package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.data.model.ApprovalCategory
import com.example.data.model.ApprovalRequest
import com.example.data.model.ApprovalStatus
import com.example.data.model.CalendarEvent
import com.example.data.model.ChatMessage
import com.example.data.model.InputSource
import com.example.data.model.MemoryCategory
import com.example.data.model.MessageRole
import com.example.data.model.PersonalMemory
import com.example.data.model.PlanStatus
import com.example.data.model.PlanStep
import com.example.data.model.ReminderItem
import com.example.data.model.RiskLevel
import com.example.data.model.TaskPlan
import com.example.data.model.UserProfile
import com.example.data.model.buildCreateTimestampFields
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

interface JarvisDataStore {
    fun observeUserProfile(userId: String): Flow<UserProfile?>
    fun observeMessages(userId: String): Flow<List<ChatMessage>>
    fun observeMemories(userId: String): Flow<List<PersonalMemory>>
    fun observePlans(userId: String): Flow<List<TaskPlan>>
    fun observeApprovals(userId: String): Flow<List<ApprovalRequest>>
    fun observeEvents(userId: String): Flow<List<CalendarEvent>>
    fun observeReminders(userId: String): Flow<List<ReminderItem>>

    suspend fun ensureUserProfile(userId: String, displayName: String): Result<Unit>
    suspend fun updatePreferences(userId: String, language: String, ttsAutoSpeak: Boolean): Result<Unit>

    suspend fun addMessage(
        userId: String,
        role: MessageRole,
        content: String,
        language: String,
        inputSource: InputSource,
        linkedPlanId: String? = null
    ): Result<String>
    suspend fun clearMessages(userId: String): Result<Unit>

    suspend fun addMemory(
        userId: String,
        title: String,
        content: String,
        category: MemoryCategory,
        source: String = "USER",
        pinned: Boolean = false
    ): Result<String>
    suspend fun updateMemory(
        userId: String,
        memoryId: String,
        title: String,
        content: String,
        category: MemoryCategory,
        pinned: Boolean
    ): Result<Unit>
    suspend fun toggleMemoryPin(userId: String, memoryId: String, pinned: Boolean): Result<Unit>
    suspend fun deleteMemory(userId: String, memoryId: String): Result<Unit>
    suspend fun getMemoriesSnapshot(userId: String): Result<List<PersonalMemory>>

    suspend fun createPlan(
        userId: String,
        goal: String,
        summary: String,
        language: String,
        steps: List<PlanStep>
    ): Result<String>
    suspend fun updatePlanProgress(
        userId: String,
        planId: String,
        status: PlanStatus,
        steps: List<PlanStep>,
        outcomeSummary: String
    ): Result<Unit>
    suspend fun cancelPlan(userId: String, planId: String, outcomeSummary: String): Result<Unit>
    suspend fun deletePlan(userId: String, planId: String): Result<Unit>
    suspend fun getPlanById(userId: String, planId: String): Result<TaskPlan?>

    suspend fun createApprovalRequest(
        userId: String,
        actionTitle: String,
        actionDescription: String,
        toolName: String,
        category: ApprovalCategory,
        riskLevel: RiskLevel,
        parametersSummary: String,
        rationale: String,
        toolAvailable: Boolean,
        linkedPlanId: String? = null,
        linkedStepId: String? = null
    ): Result<String>
    suspend fun resolveApproval(
        userId: String,
        approvalId: String,
        approved: Boolean,
        decisionNote: String,
        executionResult: String
    ): Result<Unit>
    suspend fun updateApprovalExecutionResult(
        userId: String,
        approvalId: String,
        executionResult: String
    ): Result<Unit>

    suspend fun addEvent(
        userId: String,
        title: String,
        timeLabel: String,
        dateKey: String,
        notes: String = ""
    ): Result<String>
    suspend fun deleteEvent(userId: String, eventId: String): Result<Unit>

    suspend fun addReminder(
        userId: String,
        title: String,
        timeLabel: String = ""
    ): Result<String>
    suspend fun toggleReminderCompleted(
        userId: String,
        reminderId: String,
        completed: Boolean
    ): Result<Unit>
    suspend fun deleteReminder(userId: String, reminderId: String): Result<Unit>
}

class FirestoreJarvisRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) : JarvisDataStore {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireAuthorizedUid(expectedUserId: String): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        check(uid == expectedUserId) { "Authenticated user mismatch; refusing cross-user operation." }
        return uid
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    override fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireAuthorizedUid(userId)
        val path = "users/$uid"
        emitAll(
            userDoc(uid).snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    logStreamErrorIfActive(uid, error, OperationType.GET, path)
                    throw error
                }
        )
    }

    override fun observeMessages(userId: String): Flow<List<ChatMessage>> = flow {
        val uid = requireAuthorizedUid(userId)
        val path = "users/$uid/messages"
        emitAll(
            userDoc(uid).collection("messages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamErrorIfActive(uid, error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    override fun observeMemories(userId: String): Flow<List<PersonalMemory>> = flow {
        val uid = requireAuthorizedUid(userId)
        val path = "users/$uid/memories"
        emitAll(
            userDoc(uid).collection("memories")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(PersonalMemory::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareByDescending<PersonalMemory> { it.pinned }
                                .thenByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                        )
                }
                .catch { error ->
                    logStreamErrorIfActive(uid, error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    override fun observePlans(userId: String): Flow<List<TaskPlan>> = flow {
        val uid = requireAuthorizedUid(userId)
        val path = "users/$uid/plans"
        emitAll(
            userDoc(uid).collection("plans")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(TaskPlan::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamErrorIfActive(uid, error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    override fun observeApprovals(userId: String): Flow<List<ApprovalRequest>> = flow {
        val uid = requireAuthorizedUid(userId)
        val path = "users/$uid/approvals"
        emitAll(
            userDoc(uid).collection("approvals")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(ApprovalRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareByDescending<ApprovalRequest> { it.status == ApprovalStatus.PENDING.name }
                                .thenByDescending { it.createdAt ?: Timestamp(0, 0) }
                        )
                }
                .catch { error ->
                    logStreamErrorIfActive(uid, error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    override fun observeEvents(userId: String): Flow<List<CalendarEvent>> = flow {
        val uid = requireAuthorizedUid(userId)
        val path = "users/$uid/events"
        emitAll(
            userDoc(uid).collection("events")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(CalendarEvent::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamErrorIfActive(uid, error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    override fun observeReminders(userId: String): Flow<List<ReminderItem>> = flow {
        val uid = requireAuthorizedUid(userId)
        val path = "users/$uid/reminders"
        emitAll(
            userDoc(uid).collection("reminders")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(ReminderItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareBy<ReminderItem> { it.completed }
                                .thenByDescending { it.createdAt ?: Timestamp(0, 0) }
                        )
                }
                .catch { error ->
                    logStreamErrorIfActive(uid, error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    private fun logStreamErrorIfActive(
        uid: String,
        error: Throwable,
        operation: OperationType,
        path: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, operation, path)
        }
    }

    override suspend fun ensureUserProfile(userId: String, displayName: String): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireAuthorizedUid(userId)
            val docRef = userDoc(uid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val safeName = displayName.trim().ifBlank { "Commander" }.take(80)
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "preferredLanguage" to "en",
                    "ttsAutoSpeak" to false
                ) + buildCreateTimestampFields()
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override suspend fun updatePreferences(
        userId: String,
        language: String,
        ttsAutoSpeak: Boolean
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireAuthorizedUid(userId)
            val safeLang = if (language == "bn") "bn" else "en"
            userDoc(uid).update(
                mapOf(
                    "preferredLanguage" to safeLang,
                    "ttsAutoSpeak" to ttsAutoSpeak,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun addMessage(
        userId: String,
        role: MessageRole,
        content: String,
        language: String,
        inputSource: InputSource,
        linkedPlanId: String?
    ): Result<String> {
        var path = "users/$userId/messages"
        return try {
            val uid = requireAuthorizedUid(userId)
            val cleanContent = content.trim().take(12000)
            require(cleanContent.isNotEmpty()) { "Message content cannot be blank." }
            val safeLang = if (language == "bn") "bn" else "en"
            val docRef = userDoc(uid).collection("messages").document()
            path = docRef.path
            val rawMap: Map<String, Any?> = mapOf(
                "role" to role.name,
                "content" to cleanContent,
                "language" to safeLang,
                "inputSource" to inputSource.name,
                "linkedPlanId" to linkedPlanId?.takeIf { it.isNotBlank() }?.take(128),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val payload = rawMap.filterValues { it != null }.mapValues { it.value!! }
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun clearMessages(userId: String): Result<Unit> {
        val path = "users/$userId/messages"
        return try {
            val uid = requireAuthorizedUid(userId)
            val snapshot = userDoc(uid).collection("messages").get().await()
            val docs = snapshot.documents
            docs.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { batch.delete(it.reference) }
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

    override suspend fun addMemory(
        userId: String,
        title: String,
        content: String,
        category: MemoryCategory,
        source: String,
        pinned: Boolean
    ): Result<String> {
        var path = "users/$userId/memories"
        return try {
            val uid = requireAuthorizedUid(userId)
            val cleanTitle = title.trim().take(120)
            val cleanContent = content.trim().take(2000)
            require(cleanTitle.isNotEmpty() && cleanContent.isNotEmpty()) {
                "Memory title and content must not be blank."
            }
            val safeSource = if (source == "AGENT_APPROVED") "AGENT_APPROVED" else "USER"
            val docRef = userDoc(uid).collection("memories").document()
            path = docRef.path
            val payload = mapOf(
                "title" to cleanTitle,
                "content" to cleanContent,
                "category" to category.name,
                "source" to safeSource,
                "pinned" to pinned
            ) + buildCreateTimestampFields()
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun updateMemory(
        userId: String,
        memoryId: String,
        title: String,
        content: String,
        category: MemoryCategory,
        pinned: Boolean
    ): Result<Unit> {
        val path = "users/$userId/memories/$memoryId"
        return try {
            val uid = requireAuthorizedUid(userId)
            require(memoryId.isNotBlank()) { "Memory ID must not be blank." }
            val cleanTitle = title.trim().take(120)
            val cleanContent = content.trim().take(2000)
            require(cleanTitle.isNotEmpty() && cleanContent.isNotEmpty()) {
                "Memory title and content must not be blank."
            }
            userDoc(uid).collection("memories").document(memoryId).update(
                mapOf(
                    "title" to cleanTitle,
                    "content" to cleanContent,
                    "category" to category.name,
                    "pinned" to pinned,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun toggleMemoryPin(userId: String, memoryId: String, pinned: Boolean): Result<Unit> {
        val path = "users/$userId/memories/$memoryId"
        return try {
            val uid = requireAuthorizedUid(userId)
            require(memoryId.isNotBlank()) { "Memory ID must not be blank." }
            userDoc(uid).collection("memories").document(memoryId).update(
                mapOf(
                    "pinned" to pinned,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteMemory(userId: String, memoryId: String): Result<Unit> {
        val path = "users/$userId/memories/$memoryId"
        return try {
            val uid = requireAuthorizedUid(userId)
            require(memoryId.isNotBlank()) { "Memory ID must not be blank." }
            userDoc(uid).collection("memories").document(memoryId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    override suspend fun getMemoriesSnapshot(userId: String): Result<List<PersonalMemory>> {
        val path = "users/$userId/memories"
        return try {
            val uid = requireAuthorizedUid(userId)
            val snap = userDoc(uid).collection("memories")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .limit(25)
                .get()
                .await()
            val list = snap.toObjects(PersonalMemory::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            Result.success(list)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    override suspend fun createPlan(
        userId: String,
        goal: String,
        summary: String,
        language: String,
        steps: List<PlanStep>
    ): Result<String> {
        var path = "users/$userId/plans"
        return try {
            val uid = requireAuthorizedUid(userId)
            val boundedSteps = steps.take(20)
            require(boundedSteps.isNotEmpty()) { "Plan must contain at least one step." }
            val cleanGoal = goal.trim().take(500)
            val cleanSummary = summary.trim().ifBlank { cleanGoal }.take(1500)
            require(cleanGoal.isNotEmpty()) { "Plan goal must not be blank." }
            val safeLang = if (language == "bn") "bn" else "en"
            val docRef = userDoc(uid).collection("plans").document()
            path = docRef.path
            val payload = mapOf(
                "goal" to cleanGoal,
                "summary" to cleanSummary,
                "language" to safeLang,
                "status" to PlanStatus.DRAFT.name,
                "completedSteps" to 0,
                "totalSteps" to boundedSteps.size,
                "steps" to boundedSteps.map { it.toMap() },
                "outcomeSummary" to ""
            ) + buildCreateTimestampFields()
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun updatePlanProgress(
        userId: String,
        planId: String,
        status: PlanStatus,
        steps: List<PlanStep>,
        outcomeSummary: String
    ): Result<Unit> {
        val path = "users/$userId/plans/$planId"
        return try {
            val uid = requireAuthorizedUid(userId)
            require(planId.isNotBlank()) { "Plan ID must not be blank." }
            val boundedSteps = steps.take(20)
            require(boundedSteps.isNotEmpty()) { "Plan must contain at least one step." }
            val completedCount = boundedSteps.count { it.status == "VERIFIED_SUCCESS" }
                .coerceAtMost(boundedSteps.size)
            userDoc(uid).collection("plans").document(planId).update(
                mapOf(
                    "status" to status.name,
                    "completedSteps" to completedCount,
                    "totalSteps" to boundedSteps.size,
                    "steps" to boundedSteps.map { it.toMap() },
                    "outcomeSummary" to outcomeSummary.take(2000),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun cancelPlan(userId: String, planId: String, outcomeSummary: String): Result<Unit> {
        val path = "users/$userId/plans/$planId"
        return try {
            val uid = requireAuthorizedUid(userId)
            require(planId.isNotBlank()) { "Plan ID must not be blank." }
            userDoc(uid).collection("plans").document(planId).update(
                mapOf(
                    "status" to PlanStatus.CANCELLED.name,
                    "outcomeSummary" to outcomeSummary.take(2000),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun deletePlan(userId: String, planId: String): Result<Unit> {
        val path = "users/$userId/plans/$planId"
        return try {
            val uid = requireAuthorizedUid(userId)
            require(planId.isNotBlank()) { "Plan ID must not be blank." }
            userDoc(uid).collection("plans").document(planId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    override suspend fun getPlanById(userId: String, planId: String): Result<TaskPlan?> {
        val path = "users/$userId/plans/$planId"
        return try {
            val uid = requireAuthorizedUid(userId)
            require(planId.isNotBlank()) { "Plan ID must not be blank." }
            val snap = userDoc(uid).collection("plans").document(planId).get().await()
            val plan = if (snap.exists()) {
                snap.toObject(TaskPlan::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            } else null
            Result.success(plan)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    override suspend fun createApprovalRequest(
        userId: String,
        actionTitle: String,
        actionDescription: String,
        toolName: String,
        category: ApprovalCategory,
        riskLevel: RiskLevel,
        parametersSummary: String,
        rationale: String,
        toolAvailable: Boolean,
        linkedPlanId: String?,
        linkedStepId: String?
    ): Result<String> {
        var path = "users/$userId/approvals"
        return try {
            val uid = requireAuthorizedUid(userId)
            val safeRisk = if (riskLevel == RiskLevel.LOW) RiskLevel.MEDIUM else riskLevel
            val cleanTitle = actionTitle.trim().ifBlank { "Sensitive Action Approval" }.take(160)
            val cleanDesc = actionDescription.trim().ifBlank { cleanTitle }.take(1500)
            val cleanTool = toolName.trim().ifBlank { "external_automation" }.take(80)
            val docRef = userDoc(uid).collection("approvals").document()
            path = docRef.path
            val rawMap: Map<String, Any?> = mapOf(
                "actionTitle" to cleanTitle,
                "actionDescription" to cleanDesc,
                "toolName" to cleanTool,
                "category" to category.name,
                "riskLevel" to safeRisk.name,
                "parametersSummary" to parametersSummary.trim().take(1000),
                "rationale" to rationale.trim().take(1000),
                "toolAvailable" to toolAvailable,
                "status" to ApprovalStatus.PENDING.name,
                "decisionNote" to "",
                "executionResult" to "",
                "linkedPlanId" to linkedPlanId?.takeIf { it.isNotBlank() }?.take(128),
                "linkedStepId" to linkedStepId?.takeIf { it.isNotBlank() }?.take(128),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val payload = rawMap.filterValues { it != null }.mapValues { it.value!! }
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun resolveApproval(
        userId: String,
        approvalId: String,
        approved: Boolean,
        decisionNote: String,
        executionResult: String
    ): Result<Unit> {
        val path = "users/$userId/approvals/$approvalId"
        return try {
            val uid = requireAuthorizedUid(userId)
            require(approvalId.isNotBlank()) { "Approval ID must not be blank." }
            userDoc(uid).collection("approvals").document(approvalId).update(
                mapOf(
                    "status" to if (approved) ApprovalStatus.APPROVED.name else ApprovalStatus.DENIED.name,
                    "decisionNote" to decisionNote.trim().take(500),
                    "executionResult" to executionResult.trim().take(1500),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun updateApprovalExecutionResult(
        userId: String,
        approvalId: String,
        executionResult: String
    ): Result<Unit> {
        val path = "users/$userId/approvals/$approvalId"
        return try {
            val uid = requireAuthorizedUid(userId)
            require(approvalId.isNotBlank()) { "Approval ID must not be blank." }
            userDoc(uid).collection("approvals").document(approvalId).update(
                mapOf(
                    "executionResult" to executionResult.trim().take(1500),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun addEvent(
        userId: String,
        title: String,
        timeLabel: String,
        dateKey: String,
        notes: String
    ): Result<String> {
        var path = "users/$userId/events"
        return try {
            val uid = requireAuthorizedUid(userId)
            val cleanTitle = title.trim().take(160)
            val cleanTime = timeLabel.trim().ifBlank { "All day" }.take(40)
            val cleanDate = dateKey.trim().ifBlank { "today" }.take(20)
            require(cleanTitle.isNotEmpty()) { "Event title cannot be blank." }
            val docRef = userDoc(uid).collection("events").document()
            path = docRef.path
            val payload = mapOf(
                "title" to cleanTitle,
                "timeLabel" to cleanTime,
                "dateKey" to cleanDate,
                "notes" to notes.trim().take(400)
            ) + buildCreateTimestampFields()
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteEvent(userId: String, eventId: String): Result<Unit> {
        val path = "users/$userId/events/$eventId"
        return try {
            val uid = requireAuthorizedUid(userId)
            require(eventId.isNotBlank()) { "Event ID cannot be blank." }
            userDoc(uid).collection("events").document(eventId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    override suspend fun addReminder(
        userId: String,
        title: String,
        timeLabel: String
    ): Result<String> {
        var path = "users/$userId/reminders"
        return try {
            val uid = requireAuthorizedUid(userId)
            val cleanTitle = title.trim().take(160)
            require(cleanTitle.isNotEmpty()) { "Reminder title cannot be blank." }
            val docRef = userDoc(uid).collection("reminders").document()
            path = docRef.path
            val payload = mapOf(
                "title" to cleanTitle,
                "timeLabel" to timeLabel.trim().take(40),
                "completed" to false
            ) + buildCreateTimestampFields()
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun toggleReminderCompleted(
        userId: String,
        reminderId: String,
        completed: Boolean
    ): Result<Unit> {
        val path = "users/$userId/reminders/$reminderId"
        return try {
            val uid = requireAuthorizedUid(userId)
            require(reminderId.isNotBlank()) { "Reminder ID cannot be blank." }
            userDoc(uid).collection("reminders").document(reminderId).update(
                mapOf(
                    "completed" to completed,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteReminder(userId: String, reminderId: String): Result<Unit> {
        val path = "users/$userId/reminders/$reminderId"
        return try {
            val uid = requireAuthorizedUid(userId)
            require(reminderId.isNotBlank()) { "Reminder ID cannot be blank." }
            userDoc(uid).collection("reminders").document(reminderId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
