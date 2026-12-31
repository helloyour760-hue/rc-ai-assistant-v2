package com.example.ui

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.ApprovalCategory
import com.example.data.model.CodePlatform
import com.example.data.model.CodeProject
import com.example.data.model.CustomToolSpec
import com.example.data.model.ExecutionLog
import com.example.data.model.LogLevel
import com.example.data.model.ResearchMode
import com.example.data.model.ResearchReport
import com.example.data.model.RiskLevel
import com.example.data.model.VideoFormat
import com.example.data.model.VideoProject
import com.example.data.repository.EcosystemDataStore
import com.example.data.repository.JarvisDataStore
import com.example.domain.agent.ModularToolRegistry
import com.example.domain.coding.CodingAgentService
import com.example.domain.research.ResearchEngineService
import com.example.domain.video.OnDeviceMp4Renderer
import com.example.domain.video.VideoProductionConfig
import com.example.domain.video.VideoProductionOrchestrator
import com.example.domain.voice.VoicePersonality
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

private const val TAG = "EcosystemViewModel"
private const val STOP_TIMEOUT_MS = 5_000L

data class VideoLiveProgress(
    val isRunning: Boolean = false,
    val stage: Int = 0,
    val stageLabel: String = "",
    val activeAgentName: String = ""
)

class EcosystemViewModel(
    private val appContext: Context,
    private val ecosystemStore: EcosystemDataStore,
    private val jarvisStore: JarvisDataStore,
    private val researchService: ResearchEngineService,
    private val codingService: CodingAgentService,
    private val videoOrchestrator: VideoProductionOrchestrator,
    private val currentUserId: String
) : ViewModel() {

    val executionLogsState: StateFlow<StreamUiState<List<ExecutionLog>>> =
        ecosystemStore.observeExecutionLogs(currentUserId).toSafeUiState("Failed to load execution logs")

    val videoProjectsState: StateFlow<StreamUiState<List<VideoProject>>> =
        ecosystemStore.observeVideoProjects(currentUserId).toSafeUiState("Failed to load video projects")

    val researchReportsState: StateFlow<StreamUiState<List<ResearchReport>>> =
        ecosystemStore.observeResearchReports(currentUserId).toSafeUiState("Failed to load research reports")

    val codeProjectsState: StateFlow<StreamUiState<List<CodeProject>>> =
        ecosystemStore.observeCodeProjects(currentUserId).toSafeUiState("Failed to load code projects")

    val customToolsState: StateFlow<StreamUiState<List<CustomToolSpec>>> =
        ecosystemStore.observeCustomTools(currentUserId).toSafeUiState("Failed to load tool registry")

    private val _videoProgress = MutableStateFlow(VideoLiveProgress())
    val videoProgress: StateFlow<VideoLiveProgress> = _videoProgress.asStateFlow()

    private val _prefilledVideoTopic = MutableStateFlow("")
    val prefilledVideoTopic: StateFlow<String> = _prefilledVideoTopic.asStateFlow()

    private val _isResearching = MutableStateFlow(false)
    val isResearching: StateFlow<Boolean> = _isResearching.asStateFlow()

    private val _isGeneratingCode = MutableStateFlow(false)
    val isGeneratingCode: StateFlow<Boolean> = _isGeneratingCode.asStateFlow()

    private val _debuggingProjectId = MutableStateFlow<String?>(null)
    val debuggingProjectId: StateFlow<String?> = _debuggingProjectId.asStateFlow()

    private val _testingToolId = MutableStateFlow<String?>(null)
    val testingToolId: StateFlow<String?> = _testingToolId.asStateFlow()

    private val _statusNotice = MutableStateFlow<String?>(null)
    val statusNotice: StateFlow<String?> = _statusNotice.asStateFlow()

    private val _statusError = MutableStateFlow<String?>(null)
    val statusError: StateFlow<String?> = _statusError.asStateFlow()

    private var activeVideoJob: Job? = null

    private fun <T> Flow<T>.toSafeUiState(fallbackError: String): StateFlow<StreamUiState<T>> =
        this.map<T, StreamUiState<T>> { StreamUiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, fallbackError, rootError)
                emit(StreamUiState.Error(rootError.message ?: fallbackError))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = StreamUiState.Loading
            )

    private suspend fun logEvent(
        missionId: String = "",
        agentId: String,
        agentName: String,
        toolName: String = "",
        level: LogLevel,
        message: String
    ) {
        ecosystemStore.appendLog(
            userId = currentUserId,
            missionId = missionId,
            agentId = agentId,
            agentName = agentName,
            toolName = toolName,
            level = level,
            message = message,
            verified = level == LogLevel.SUCCESS
        )
    }

    fun clearNotice() {
        _statusNotice.value = null
    }

    fun clearError() {
        _statusError.value = null
    }

    fun prefillVideoTopic(topic: String) {
        _prefilledVideoTopic.value = topic.trim()
    }

    // --- RESEARCH ENGINE ---

    fun runGroundedResearch(query: String, mode: ResearchMode, languageCode: String) {
        val clean = query.trim()
        if (clean.isEmpty() || _isResearching.value) return
        viewModelScope.launch {
            _statusError.value = null
            _isResearching.value = true
            try {
                logEvent(
                    agentId = if (mode == ResearchMode.URL_INSPECT) "web_browsing_agent" else "research_agent",
                    agentName = if (mode == ResearchMode.URL_INSPECT) "Web Browsing Agent" else "Research Agent",
                    toolName = if (mode == ResearchMode.URL_INSPECT) "fetch_web_page" else "google_search_research",
                    level = LogLevel.INFO,
                    message = "Started ${mode.labelEn}: ${clean.take(260)}"
                )

                val result = researchService.runResearch(clean, mode, languageCode)
                result.fold(
                    onSuccess = { outcome ->
                        val saved = ecosystemStore.saveResearchReport(
                            userId = currentUserId,
                            query = outcome.query,
                            mode = outcome.mode,
                            language = languageCode,
                            summary = outcome.summary,
                            keyFindings = outcome.keyFindings,
                            competitorAnalysis = outcome.competitorAnalysis,
                            searchQueries = outcome.searchQueriesUsed,
                            sources = outcome.verifiedSources
                        )
                        saved.fold(
                            onSuccess = { reportId ->
                                logEvent(
                                    missionId = reportId,
                                    agentId = "research_agent",
                                    agentName = "Research Agent",
                                    toolName = "google_search_research",
                                    level = LogLevel.SUCCESS,
                                    message = "Research saved (${outcome.verifiedSources.size} verified sources) — ${outcome.summary.take(240)}"
                                )
                                _statusNotice.value = if (languageCode == "bn") {
                                    "রিসার্চ রিপোর্ট সম্পন্ন (${outcome.verifiedSources.size}টি যাচাইকৃত উৎস)।"
                                } else {
                                    "Research report saved (${outcome.verifiedSources.size} verified web sources)."
                                }
                            },
                            onFailure = { err ->
                                _statusError.value = err.localizedMessage ?: "Failed to save research report."
                            }
                        )
                    },
                    onFailure = { err ->
                        logEvent(
                            agentId = "research_agent",
                            agentName = "Research Agent",
                            toolName = "google_search_research",
                            level = LogLevel.ERROR,
                            message = "Research failed: ${err.localizedMessage ?: "Unknown research error"}"
                        )
                        _statusError.value = err.localizedMessage ?: "Grounded research failed."
                    }
                )
            } finally {
                _isResearching.value = false
            }
        }
    }

    fun deleteResearchReport(report: ResearchReport) {
        viewModelScope.launch {
            ecosystemStore.deleteResearchReport(currentUserId, report.id)
                .onFailure { _statusError.value = it.localizedMessage ?: "Unable to delete report." }
        }
    }

    fun openSourceUrl(url: String) {
        val opened = ModularToolRegistry.openUrlInBrowser(appContext, url)
        if (!opened) {
            _statusError.value = "Unable to open URL in browser."
        }
    }

    // --- CODING & DEVELOPMENT AGENT ---

    fun generateCodeProject(platform: CodePlatform, prompt: String, languageCode: String) {
        val clean = prompt.trim()
        if (clean.isEmpty() || _isGeneratingCode.value) return
        viewModelScope.launch {
            _statusError.value = null
            _isGeneratingCode.value = true
            try {
                logEvent(
                    agentId = "coding_agent",
                    agentName = "Coding Agent",
                    toolName = "generate_code_workspace",
                    level = LogLevel.INFO,
                    message = "Architecting ${platform.labelEn} project: ${clean.take(260)}"
                )
                val result = codingService.generateProject(platform, clean, languageCode)
                result.fold(
                    onSuccess = { workspace ->
                        ecosystemStore.createCodeProject(
                            userId = currentUserId,
                            name = workspace.name,
                            platform = platform,
                            prompt = clean,
                            summary = workspace.summary,
                            files = workspace.files,
                            testPlan = workspace.testPlan
                        ).fold(
                            onSuccess = { projId ->
                                logEvent(
                                    missionId = projId,
                                    agentId = "coding_agent",
                                    agentName = "Coding Agent",
                                    toolName = "generate_code_workspace",
                                    level = LogLevel.SUCCESS,
                                    message = "Generated '${workspace.name}' (${workspace.files.size} files) — ${workspace.summary.take(220)}"
                                )
                                _statusNotice.value = if (languageCode == "bn") {
                                    "কোড প্রোজেক্ট '${workspace.name}' তৈরি হয়েছে (${workspace.files.size}টি ফাইল)।"
                                } else {
                                    "Generated '${workspace.name}' with ${workspace.files.size} source files."
                                }
                            },
                            onFailure = { err ->
                                _statusError.value = err.localizedMessage ?: "Failed to save code project."
                            }
                        )
                    },
                    onFailure = { err ->
                        logEvent(
                            agentId = "coding_agent",
                            agentName = "Coding Agent",
                            toolName = "generate_code_workspace",
                            level = LogLevel.ERROR,
                            message = "Code generation failed: ${err.localizedMessage ?: "Unknown coding error"}"
                        )
                        _statusError.value = err.localizedMessage ?: "Code generation failed."
                    }
                )
            } finally {
                _isGeneratingCode.value = false
            }
        }
    }

    fun debugCodeProject(project: CodeProject, errorLogOrRequest: String, languageCode: String) {
        if (_debuggingProjectId.value != null) return
        viewModelScope.launch {
            _statusError.value = null
            _debuggingProjectId.value = project.id
            try {
                logEvent(
                    missionId = project.id,
                    agentId = "coding_agent",
                    agentName = "Coding Agent",
                    toolName = "debug_code_error",
                    level = LogLevel.INFO,
                    message = "Debugging '${project.name}': ${errorLogOrRequest.take(260)}"
                )
                val fixResult = codingService.debugAndFixProject(project, errorLogOrRequest, languageCode)
                fixResult.fold(
                    onSuccess = { outcome ->
                        ecosystemStore.updateCodeProject(
                            userId = currentUserId,
                            projectId = project.id,
                            name = project.name,
                            summary = project.summary,
                            files = outcome.updatedFiles,
                            testPlan = outcome.updatedTestPlan,
                            debugNotes = outcome.rootCauseAnalysis,
                            status = "DEBUGGED"
                        ).fold(
                            onSuccess = {
                                logEvent(
                                    missionId = project.id,
                                    agentId = "coding_agent",
                                    agentName = "Coding Agent",
                                    toolName = "debug_code_error",
                                    level = LogLevel.SUCCESS,
                                    message = "Applied fix to '${project.name}' — ${outcome.rootCauseAnalysis.take(220)}"
                                )
                                _statusNotice.value = if (languageCode == "bn") {
                                    "ত্রুটি বিশ্লেষণ ও কোড ফিক্স সম্পন্ন হয়েছে।"
                                } else {
                                    "Root cause diagnosed and code updated."
                                }
                            },
                            onFailure = { err ->
                                _statusError.value = err.localizedMessage ?: "Failed to update project."
                            }
                        )
                    },
                    onFailure = { err ->
                        _statusError.value = err.localizedMessage ?: "Debug analysis failed."
                    }
                )
            } finally {
                _debuggingProjectId.value = null
            }
        }
    }

    fun deleteCodeProject(project: CodeProject) {
        viewModelScope.launch {
            ecosystemStore.deleteCodeProject(currentUserId, project.id)
                .onFailure { _statusError.value = it.localizedMessage ?: "Unable to delete project." }
        }
    }

    fun exportCodeProject(project: CodeProject) {
        val ok = CodingAgentService.exportProjectViaShareSheet(appContext, project)
        if (!ok) {
            _statusError.value = "Unable to export code project."
        }
    }

    // --- 14-STAGE VIDEO AUTOMATION STUDIO ---

    fun startVideoProduction(
        topic: String,
        format: VideoFormat,
        aspectRatio: String,
        durationSeconds: Int,
        languageCode: String,
        voicePersonality: VoicePersonality
    ) {
        val cleanTopic = topic.trim()
        if (cleanTopic.isEmpty() || _videoProgress.value.isRunning) return

        activeVideoJob?.cancel()
        activeVideoJob = viewModelScope.launch {
            _statusError.value = null
            _videoProgress.value = VideoLiveProgress(
                isRunning = true,
                stage = 1,
                stageLabel = "Initializing 14-stage pipeline...",
                activeAgentName = "Research Agent"
            )
            try {
                val config = VideoProductionConfig(
                    topic = cleanTopic,
                    format = format,
                    aspectRatio = aspectRatio,
                    durationSeconds = durationSeconds,
                    languageCode = languageCode,
                    voicePersonality = voicePersonality
                )
                val result = videoOrchestrator.runFourteenStagePipeline(
                    userId = currentUserId,
                    config = config,
                    onStageUpdate = { stage, label, agent ->
                        _videoProgress.value = VideoLiveProgress(
                            isRunning = true,
                            stage = stage,
                            stageLabel = label,
                            activeAgentName = agent
                        )
                    }
                )
                result.fold(
                    onSuccess = {
                        _statusNotice.value = if (languageCode == "bn") {
                            "১৪-ধাপের ভিডিও প্রোডাকশন সম্পন্ন! MP4 ফাইল প্রস্তুত।"
                        } else {
                            "14-stage video production complete! Playable MP4 file delivered."
                        }
                    },
                    onFailure = { err ->
                        _statusError.value = err.localizedMessage ?: "Video production failed."
                    }
                )
            } finally {
                _videoProgress.value = VideoLiveProgress(isRunning = false)
            }
        }
    }

    fun cancelVideoProduction() {
        activeVideoJob?.cancel()
        activeVideoJob = null
        _videoProgress.value = VideoLiveProgress(isRunning = false)
        _statusNotice.value = "Video production cancelled."
    }

    fun deleteVideoProject(project: VideoProject) {
        viewModelScope.launch {
            ecosystemStore.deleteVideoProject(currentUserId, project.id)
                .onFailure { _statusError.value = it.localizedMessage ?: "Unable to delete video project." }
        }
    }

    fun playRenderedVideo(project: VideoProject) {
        val path = project.localVideoPath
        if (path.isBlank()) {
            _statusError.value = "No rendered MP4 file found for this project."
            return
        }
        val opened = OnDeviceMp4Renderer.openVideoInPlayer(appContext, File(path))
        if (!opened) {
            _statusError.value = "No video player app available or MP4 file missing."
        }
    }

    fun shareRenderedVideo(project: VideoProject) {
        val path = project.localVideoPath
        if (path.isBlank()) {
            _statusError.value = "No rendered MP4 file found to share."
            return
        }
        val shared = OnDeviceMp4Renderer.shareVideoFile(
            context = appContext,
            mp4File = File(path),
            title = project.title.ifBlank { project.topic }
        )
        if (!shared) {
            _statusError.value = "Unable to launch Share Sheet for this MP4 file."
        }
    }

    fun saveVideoToGallery(project: VideoProject) {
        val path = project.localVideoPath
        if (path.isBlank()) {
            _statusError.value = "No rendered MP4 file available to save."
            return
        }
        viewModelScope.launch {
            val res = OnDeviceMp4Renderer.saveVideoToMediaStore(
                context = appContext,
                mp4File = File(path),
                title = project.title.ifBlank { project.topic }
            )
            res.fold(
                onSuccess = {
                    _statusNotice.value = "Saved MP4 to Movies/RC Studio gallery."
                },
                onFailure = { err ->
                    _statusError.value = err.localizedMessage ?: "Failed to save MP4 to gallery."
                }
            )
        }
    }

    // --- MODULAR TOOL ECOSYSTEM ---

    fun registerCustomTool(
        name: String,
        displayName: String,
        description: String,
        endpointUrl: String,
        httpMethod: String,
        inputSchemaJson: String,
        outputSchemaJson: String,
        permissionNote: String,
        requiresApproval: Boolean
    ) {
        viewModelScope.launch {
            val result = ecosystemStore.addCustomTool(
                userId = currentUserId,
                name = name,
                displayName = displayName,
                description = description,
                endpointUrl = endpointUrl,
                httpMethod = httpMethod,
                inputSchemaJson = inputSchemaJson,
                outputSchemaJson = outputSchemaJson,
                permissionNote = permissionNote,
                requiresApproval = requiresApproval
            )
            result.fold(
                onSuccess = { id ->
                    logEvent(
                        missionId = id,
                        agentId = "android_automation_agent",
                        agentName = "Android Automation Agent",
                        toolName = name,
                        level = LogLevel.SUCCESS,
                        message = "Registered custom HTTPS tool '$displayName' ($httpMethod $endpointUrl)"
                    )
                    _statusNotice.value = "Added '$displayName' to RC Tool Registry."
                },
                onFailure = { err ->
                    _statusError.value = err.localizedMessage ?: "Failed to register custom tool."
                }
            )
        }
    }

    fun toggleCustomTool(tool: CustomToolSpec) {
        viewModelScope.launch {
            ecosystemStore.toggleCustomTool(currentUserId, tool.id, !tool.enabled)
                .onFailure { _statusError.value = it.localizedMessage ?: "Unable to toggle tool." }
        }
    }

    fun deleteCustomTool(tool: CustomToolSpec) {
        viewModelScope.launch {
            ecosystemStore.deleteCustomTool(currentUserId, tool.id)
                .onFailure { _statusError.value = it.localizedMessage ?: "Unable to delete tool." }
        }
    }

    fun invokeOrRequestCustomTool(tool: CustomToolSpec, payloadJson: String, forceApproved: Boolean = false) {
        if (_testingToolId.value != null) return
        viewModelScope.launch {
            if (tool.requiresApproval && !forceApproved) {
                val normalizedPayload = payloadJson.trim().ifBlank { "{}" }
                jarvisStore.createApprovalRequest(
                    userId = currentUserId,
                    actionTitle = "Invoke Webhook: ${tool.displayName}",
                    actionDescription = "${tool.httpMethod} ${tool.endpointUrl}\nPayload: ${normalizedPayload.take(200)}",
                    toolName = "custom_webhook",
                    category = ApprovalCategory.AUTOMATION,
                    riskLevel = RiskLevel.HIGH,
                    parametersSummary = normalizedPayload.take(500),
                    rationale = "External webhook call paused for explicit user review before transmitting data.",
                    toolAvailable = true,
                    linkedPlanId = null,
                    linkedStepId = "custom_tool:${tool.id}"
                )
                logEvent(
                    missionId = tool.id,
                    agentId = "android_automation_agent",
                    agentName = "Android Automation Agent",
                    toolName = tool.name,
                    level = LogLevel.APPROVAL,
                    message = "Approval requested for '${tool.displayName}' (${tool.httpMethod} ${tool.endpointUrl})"
                )
                _statusNotice.value = "Approval request created in Vault > Approvals before invoking '${tool.displayName}'."
                return@launch
            }

            _testingToolId.value = tool.id
            try {
                val res = ModularToolRegistry.invokeCustomWebhook(tool, payloadJson)
                res.fold(
                    onSuccess = { responseText ->
                        logEvent(
                            missionId = tool.id,
                            agentId = "android_automation_agent",
                            agentName = "Android Automation Agent",
                            toolName = tool.name,
                            level = LogLevel.SUCCESS,
                            message = "Webhook '${tool.displayName}' succeeded — ${responseText.take(260)}"
                        )
                        _statusNotice.value = responseText.take(180)
                    },
                    onFailure = { err ->
                        val msg = err.localizedMessage ?: "Webhook invocation failed"
                        logEvent(
                            missionId = tool.id,
                            agentId = "android_automation_agent",
                            agentName = "Android Automation Agent",
                            toolName = tool.name,
                            level = LogLevel.ERROR,
                            message = "Webhook '${tool.displayName}' failed — $msg"
                        )
                        _statusError.value = msg
                    }
                )
            } finally {
                _testingToolId.value = null
            }
        }
    }

    fun clearExecutionLogs() {
        viewModelScope.launch {
            ecosystemStore.clearLogs(currentUserId)
                .onFailure { _statusError.value = it.localizedMessage ?: "Unable to clear logs." }
        }
    }
}
