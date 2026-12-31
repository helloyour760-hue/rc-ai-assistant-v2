package com.example.data.repository

import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.data.model.CodePlatform
import com.example.data.model.CodeProject
import com.example.data.model.CustomToolSpec
import com.example.data.model.ExecutionLog
import com.example.data.model.GeneratedCodeFile
import com.example.data.model.LogLevel
import com.example.data.model.ResearchMode
import com.example.data.model.ResearchReport
import com.example.data.model.VerifiedSource
import com.example.data.model.VideoFormat
import com.example.data.model.VideoProject
import com.example.data.model.VideoProjectStatus
import com.example.data.model.VideoScene
import com.example.data.model.buildCreateTimestampFields
import com.example.domain.agent.ModularToolRegistry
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

interface EcosystemDataStore {
    fun observeExecutionLogs(userId: String): Flow<List<ExecutionLog>>
    fun observeVideoProjects(userId: String): Flow<List<VideoProject>>
    fun observeResearchReports(userId: String): Flow<List<ResearchReport>>
    fun observeCodeProjects(userId: String): Flow<List<CodeProject>>
    fun observeCustomTools(userId: String): Flow<List<CustomToolSpec>>

    suspend fun appendLog(
        userId: String,
        missionId: String,
        agentId: String,
        agentName: String,
        toolName: String,
        level: LogLevel,
        message: String,
        verified: Boolean
    ): Result<String>
    suspend fun clearLogs(userId: String): Result<Unit>

    suspend fun createVideoProject(
        userId: String,
        topic: String,
        format: VideoFormat,
        aspectRatio: String,
        durationSeconds: Int,
        language: String
    ): Result<String>

    suspend fun updateVideoProject(
        userId: String,
        projectId: String,
        stageIndex: Int,
        status: VideoProjectStatus,
        nicheResearch: String,
        trendingAngles: String,
        competitorNotes: String,
        selectedTopicReason: String,
        title: String,
        thumbnailPrompt: String,
        script: String,
        scenes: List<VideoScene>,
        qaReport: String,
        localVideoPath: String,
        localThumbnailPath: String,
        errorNote: String
    ): Result<Unit>
    suspend fun deleteVideoProject(userId: String, projectId: String): Result<Unit>

    suspend fun saveResearchReport(
        userId: String,
        query: String,
        mode: ResearchMode,
        language: String,
        summary: String,
        keyFindings: String,
        competitorAnalysis: String,
        searchQueries: List<String>,
        sources: List<VerifiedSource>
    ): Result<String>
    suspend fun deleteResearchReport(userId: String, reportId: String): Result<Unit>

    suspend fun createCodeProject(
        userId: String,
        name: String,
        platform: CodePlatform,
        prompt: String,
        summary: String,
        files: List<GeneratedCodeFile>,
        testPlan: String,
        debugNotes: String = ""
    ): Result<String>
    suspend fun updateCodeProject(
        userId: String,
        projectId: String,
        name: String,
        summary: String,
        files: List<GeneratedCodeFile>,
        testPlan: String,
        debugNotes: String,
        status: String
    ): Result<Unit>
    suspend fun deleteCodeProject(userId: String, projectId: String): Result<Unit>

    suspend fun addCustomTool(
        userId: String,
        name: String,
        displayName: String,
        description: String,
        endpointUrl: String,
        httpMethod: String,
        inputSchemaJson: String,
        outputSchemaJson: String,
        permissionNote: String,
        requiresApproval: Boolean
    ): Result<String>
    suspend fun getCustomToolById(userId: String, toolId: String): Result<CustomToolSpec?>
    suspend fun toggleCustomTool(userId: String, toolId: String, enabled: Boolean): Result<Unit>
    suspend fun deleteCustomTool(userId: String, toolId: String): Result<Unit>
}

class FirestoreEcosystemRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) : EcosystemDataStore {

    private fun requireUid(expectedUserId: String): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("Google Sign-In required before accessing Firestore.")
        check(uid == expectedUserId) { "Cross-user operation blocked." }
        return uid
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    private fun logStreamError(uid: String, error: Throwable, op: OperationType, path: String) {
        val fsErr = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (fsErr == null && error is CancellationException) return
        val ex = fsErr ?: (error as? Exception)
        if (ex != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(ex, op, path)
        }
    }

    override fun observeExecutionLogs(userId: String): Flow<List<ExecutionLog>> = flow {
        val uid = requireUid(userId)
        val path = "users/$uid/execution_logs"
        emitAll(
            userDoc(uid).collection("execution_logs")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(100)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ExecutionLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { e -> logStreamError(uid, e, OperationType.LIST, path); throw e }
        )
    }

    override fun observeVideoProjects(userId: String): Flow<List<VideoProject>> = flow {
        val uid = requireUid(userId)
        val path = "users/$uid/video_projects"
        emitAll(
            userDoc(uid).collection("video_projects")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(30)
                .snapshots()
                .map { snap ->
                    snap.toObjects(VideoProject::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { e -> logStreamError(uid, e, OperationType.LIST, path); throw e }
        )
    }

    override fun observeResearchReports(userId: String): Flow<List<ResearchReport>> = flow {
        val uid = requireUid(userId)
        val path = "users/$uid/research_reports"
        emitAll(
            userDoc(uid).collection("research_reports")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(40)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ResearchReport::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { e -> logStreamError(uid, e, OperationType.LIST, path); throw e }
        )
    }

    override fun observeCodeProjects(userId: String): Flow<List<CodeProject>> = flow {
        val uid = requireUid(userId)
        val path = "users/$uid/code_projects"
        emitAll(
            userDoc(uid).collection("code_projects")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(30)
                .snapshots()
                .map { snap ->
                    snap.toObjects(CodeProject::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { e -> logStreamError(uid, e, OperationType.LIST, path); throw e }
        )
    }

    override fun observeCustomTools(userId: String): Flow<List<CustomToolSpec>> = flow {
        val uid = requireUid(userId)
        val path = "users/$uid/custom_tools"
        emitAll(
            userDoc(uid).collection("custom_tools")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(40)
                .snapshots()
                .map { snap ->
                    snap.toObjects(CustomToolSpec::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { e -> logStreamError(uid, e, OperationType.LIST, path); throw e }
        )
    }

    override suspend fun appendLog(
        userId: String,
        missionId: String,
        agentId: String,
        agentName: String,
        toolName: String,
        level: LogLevel,
        message: String,
        verified: Boolean
    ): Result<String> {
        var path = "users/$userId/execution_logs"
        return try {
            val uid = requireUid(userId)
            val cleanMessage = message.trim().ifBlank { "Step recorded" }.take(1500)
            val docRef = userDoc(uid).collection("execution_logs").document()
            path = docRef.path
            val payload = mapOf(
                "missionId" to missionId.trim().take(128),
                "agentId" to agentId.trim().ifBlank { "central_orchestrator" }.take(64),
                "agentName" to agentName.trim().ifBlank { "Central AI Brain" }.take(80),
                "toolName" to toolName.trim().take(80),
                "level" to level.name,
                "message" to cleanMessage,
                "verified" to verified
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

    override suspend fun clearLogs(userId: String): Result<Unit> {
        val path = "users/$userId/execution_logs"
        return try {
            val uid = requireUid(userId)
            val docs = userDoc(uid).collection("execution_logs").get().await().documents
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

    override suspend fun createVideoProject(
        userId: String,
        topic: String,
        format: VideoFormat,
        aspectRatio: String,
        durationSeconds: Int,
        language: String
    ): Result<String> {
        var path = "users/$userId/video_projects"
        return try {
            val uid = requireUid(userId)
            val cleanTopic = topic.trim().take(300)
            require(cleanTopic.isNotEmpty()) { "Video topic cannot be blank." }
            val safeAspect = if (aspectRatio in listOf("16:9", "9:16", "1:1")) aspectRatio else "16:9"
            val safeLang = if (language == "bn") "bn" else "en"
            val docRef = userDoc(uid).collection("video_projects").document()
            path = docRef.path
            val payload = mapOf(
                "topic" to cleanTopic,
                "format" to format.name,
                "aspectRatio" to safeAspect,
                "durationSeconds" to durationSeconds.coerceIn(15, 1800),
                "language" to safeLang,
                "stageIndex" to 0,
                "status" to VideoProjectStatus.RUNNING.name,
                "nicheResearch" to "",
                "trendingAngles" to "",
                "competitorNotes" to "",
                "selectedTopicReason" to "",
                "title" to "",
                "thumbnailPrompt" to "",
                "script" to "",
                "scenes" to emptyList<Map<String, Any>>(),
                "qaReport" to "",
                "localVideoPath" to "",
                "localThumbnailPath" to "",
                "errorNote" to ""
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

    override suspend fun updateVideoProject(
        userId: String,
        projectId: String,
        stageIndex: Int,
        status: VideoProjectStatus,
        nicheResearch: String,
        trendingAngles: String,
        competitorNotes: String,
        selectedTopicReason: String,
        title: String,
        thumbnailPrompt: String,
        script: String,
        scenes: List<VideoScene>,
        qaReport: String,
        localVideoPath: String,
        localThumbnailPath: String,
        errorNote: String
    ): Result<Unit> {
        val path = "users/$userId/video_projects/$projectId"
        return try {
            val uid = requireUid(userId)
            userDoc(uid).collection("video_projects").document(projectId).update(
                mapOf(
                    "stageIndex" to stageIndex.coerceIn(0, 14),
                    "status" to status.name,
                    "nicheResearch" to nicheResearch.take(3000),
                    "trendingAngles" to trendingAngles.take(2500),
                    "competitorNotes" to competitorNotes.take(2500),
                    "selectedTopicReason" to selectedTopicReason.take(1500),
                    "title" to title.take(200),
                    "thumbnailPrompt" to thumbnailPrompt.take(1000),
                    "script" to script.take(12000),
                    "scenes" to scenes.take(20).map { it.toMap() },
                    "qaReport" to qaReport.take(2000),
                    "localVideoPath" to localVideoPath.take(500),
                    "localThumbnailPath" to localThumbnailPath.take(500),
                    "errorNote" to errorNote.take(1000),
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

    override suspend fun deleteVideoProject(userId: String, projectId: String): Result<Unit> {
        val path = "users/$userId/video_projects/$projectId"
        return try {
            val uid = requireUid(userId)
            userDoc(uid).collection("video_projects").document(projectId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    override suspend fun saveResearchReport(
        userId: String,
        query: String,
        mode: ResearchMode,
        language: String,
        summary: String,
        keyFindings: String,
        competitorAnalysis: String,
        searchQueries: List<String>,
        sources: List<VerifiedSource>
    ): Result<String> {
        var path = "users/$userId/research_reports"
        return try {
            val uid = requireUid(userId)
            val cleanQuery = query.trim().take(400)
            val cleanSummary = summary.trim().ifBlank { "No findings returned." }.take(6000)
            require(cleanQuery.isNotEmpty()) { "Research query cannot be blank." }
            val safeLang = if (language == "bn") "bn" else "en"
            val docRef = userDoc(uid).collection("research_reports").document()
            path = docRef.path
            val payload = mapOf(
                "query" to cleanQuery,
                "mode" to mode.name,
                "language" to safeLang,
                "summary" to cleanSummary,
                "keyFindings" to keyFindings.trim().take(6000),
                "competitorAnalysis" to competitorAnalysis.trim().take(4000),
                "searchQueries" to searchQueries.take(20).map { it.take(160) },
                "sources" to sources.take(25).map { it.toMap() }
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

    override suspend fun deleteResearchReport(userId: String, reportId: String): Result<Unit> {
        val path = "users/$userId/research_reports/$reportId"
        return try {
            val uid = requireUid(userId)
            userDoc(uid).collection("research_reports").document(reportId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    override suspend fun createCodeProject(
        userId: String,
        name: String,
        platform: CodePlatform,
        prompt: String,
        summary: String,
        files: List<GeneratedCodeFile>,
        testPlan: String,
        debugNotes: String
    ): Result<String> {
        var path = "users/$userId/code_projects"
        return try {
            val uid = requireUid(userId)
            val cleanName = name.trim().ifBlank { "RC Project" }.take(120)
            val cleanPrompt = prompt.trim().ifBlank { cleanName }.take(1500)
            val docRef = userDoc(uid).collection("code_projects").document()
            path = docRef.path
            val payload = mapOf(
                "name" to cleanName,
                "platform" to platform.name,
                "prompt" to cleanPrompt,
                "summary" to summary.trim().take(2000),
                "files" to files.take(15).map { it.toMap() },
                "testPlan" to testPlan.trim().take(4000),
                "debugNotes" to debugNotes.trim().take(4000),
                "status" to "READY"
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

    override suspend fun updateCodeProject(
        userId: String,
        projectId: String,
        name: String,
        summary: String,
        files: List<GeneratedCodeFile>,
        testPlan: String,
        debugNotes: String,
        status: String
    ): Result<Unit> {
        val path = "users/$userId/code_projects/$projectId"
        return try {
            val uid = requireUid(userId)
            val safeStatus = if (status in listOf("READY", "DEBUGGED", "EXPORTED")) status else "READY"
            userDoc(uid).collection("code_projects").document(projectId).update(
                mapOf(
                    "name" to name.trim().ifBlank { "RC Project" }.take(120),
                    "summary" to summary.trim().take(2000),
                    "files" to files.take(15).map { it.toMap() },
                    "testPlan" to testPlan.trim().take(4000),
                    "debugNotes" to debugNotes.trim().take(4000),
                    "status" to safeStatus,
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

    override suspend fun deleteCodeProject(userId: String, projectId: String): Result<Unit> {
        val path = "users/$userId/code_projects/$projectId"
        return try {
            val uid = requireUid(userId)
            userDoc(uid).collection("code_projects").document(projectId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    override suspend fun addCustomTool(
        userId: String,
        name: String,
        displayName: String,
        description: String,
        endpointUrl: String,
        httpMethod: String,
        inputSchemaJson: String,
        outputSchemaJson: String,
        permissionNote: String,
        requiresApproval: Boolean
    ): Result<String> {
        var path = "users/$userId/custom_tools"
        return try {
            val uid = requireUid(userId)
            val cleanName = name.trim().lowercase().replace(Regex("[^a-z0-9_\\-]"), "_").take(80)
            val cleanDisplay = displayName.trim().take(120)
            val cleanDesc = description.trim().take(600)
            val cleanUrl = endpointUrl.trim().take(500)
            require(cleanName.isNotEmpty() && cleanDisplay.isNotEmpty() && cleanDesc.isNotEmpty()) {
                "Tool name, display name, and description are required."
            }
            ModularToolRegistry.validatePublicHttpsUrl(cleanUrl, resolveDns = false).getOrThrow()
            val safeMethod = if (httpMethod.uppercase() == "GET") "GET" else "POST"
            val docRef = userDoc(uid).collection("custom_tools").document()
            path = docRef.path
            val payload = mapOf(
                "name" to cleanName,
                "displayName" to cleanDisplay,
                "description" to cleanDesc,
                "endpointUrl" to cleanUrl,
                "httpMethod" to safeMethod,
                "inputSchemaJson" to inputSchemaJson.trim().ifBlank { "{}" }.take(2000),
                "outputSchemaJson" to outputSchemaJson.trim().ifBlank { "{}" }.take(2000),
                "permissionNote" to permissionNote.trim().ifBlank { "Explicit human approval enforced." }.take(400),
                "requiresApproval" to requiresApproval,
                "enabled" to true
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

    override suspend fun getCustomToolById(userId: String, toolId: String): Result<CustomToolSpec?> {
        val path = "users/$userId/custom_tools/$toolId"
        return try {
            val uid = requireUid(userId)
            val snap = userDoc(uid).collection("custom_tools").document(toolId).get().await()
            if (!snap.exists()) {
                Result.success(null)
            } else {
                Result.success(snap.toObject(CustomToolSpec::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    override suspend fun toggleCustomTool(userId: String, toolId: String, enabled: Boolean): Result<Unit> {
        val path = "users/$userId/custom_tools/$toolId"
        return try {
            val uid = requireUid(userId)
            userDoc(uid).collection("custom_tools").document(toolId).update(
                mapOf(
                    "enabled" to enabled,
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

    override suspend fun deleteCustomTool(userId: String, toolId: String): Result<Unit> {
        val path = "users/$userId/custom_tools/$toolId"
        return try {
            val uid = requireUid(userId)
            userDoc(uid).collection("custom_tools").document(toolId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
