package com.example.ui

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.AppLanguage
import com.example.data.local.LocalPreferencesStore
import com.example.data.local.RcSecurityPrefs
import com.example.data.model.ApprovalRequest
import com.example.data.model.CalendarEvent
import com.example.data.model.ChatMessage
import com.example.data.model.InputSource
import com.example.data.model.MemoryCategory
import com.example.data.model.MessageRole
import com.example.data.model.PersonalMemory
import com.example.data.model.ReminderItem
import com.example.data.model.TaskPlan
import com.example.data.repository.EcosystemDataStore
import com.example.data.repository.JarvisDataStore
import com.example.domain.agent.AppCommandLauncher
import com.example.domain.agent.AutonomousAgentEngine
import com.example.domain.agent.JarvisAiService
import com.example.domain.agent.JarvisToolExecutor
import com.example.domain.agent.LocalCommandResult
import com.example.domain.telemetry.DeviceTelemetry
import com.example.domain.telemetry.DeviceTelemetryProvider
import com.example.domain.telemetry.WeatherService
import com.example.domain.telemetry.WeatherSnapshot
import com.example.domain.voice.JarvisVoiceManager
import com.example.domain.voice.VoiceEngineState
import com.example.domain.voice.VoicePersonality
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "RCViewModel"
private const val STOP_TIMEOUT_MS = 5_000L

sealed interface StreamUiState<out T> {
    data object Loading : StreamUiState<Nothing>
    data class Success<T>(val data: T) : StreamUiState<T>
    data class Error(val message: String) : StreamUiState<Nothing>
}

class JarvisViewModel(
    private val appContext: Context,
    private val dataStore: JarvisDataStore,
    private val aiService: JarvisAiService,
    private val voiceManager: JarvisVoiceManager,
    private val telemetryProvider: DeviceTelemetryProvider,
    private val weatherService: WeatherService,
    private val localPrefs: LocalPreferencesStore,
    private val currentUserId: String,
    val currentUserName: String,
    private val ecosystemStore: EcosystemDataStore? = null,
    private val groundedResearchRunner: (suspend (String, String) -> Result<String>)? = null
) : ViewModel() {

    private val toolExecutor = JarvisToolExecutor(
        dataStore = dataStore,
        aiService = aiService,
        onSpeakText = { spoken -> voiceManager.speak(spoken) },
        appContext = appContext,
        ecosystemStore = ecosystemStore,
        groundedResearchRunner = groundedResearchRunner
    )

    private val agentEngine = AutonomousAgentEngine(
        dataStore = dataStore,
        aiService = aiService,
        toolExecutor = toolExecutor,
        ecosystemStore = ecosystemStore
    )

    val voiceState: StateFlow<VoiceEngineState> = voiceManager.state

    val telemetry: StateFlow<DeviceTelemetry> = telemetryProvider.observeTelemetry(1000L)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = telemetryProvider.readSnapshot()
        )

    private val _language = MutableStateFlow(AppLanguage.ENGLISH)
    val language: StateFlow<AppLanguage> = _language.asStateFlow()

    private val _ttsAutoSpeak = MutableStateFlow(false)
    val ttsAutoSpeak: StateFlow<Boolean> = _ttsAutoSpeak.asStateFlow()

    private val _voicePersonality = MutableStateFlow(VoicePersonality.MALE)
    val voicePersonality: StateFlow<VoicePersonality> = _voicePersonality.asStateFlow()

    private val _securityPrefs = MutableStateFlow(RcSecurityPrefs())
    val securityPrefs: StateFlow<RcSecurityPrefs> = _securityPrefs.asStateFlow()

    private val _weatherCity = MutableStateFlow("Dhaka")
    val weatherCity: StateFlow<String> = _weatherCity.asStateFlow()

    private val _weather = MutableStateFlow(WeatherSnapshot(isLoading = true))
    val weather: StateFlow<WeatherSnapshot> = _weather.asStateFlow()

    private val _streamingReply = MutableStateFlow<String?>(null)
    val streamingReply: StateFlow<String?> = _streamingReply.asStateFlow()

    private val _isGeneratingChat = MutableStateFlow(false)
    val isGeneratingChat: StateFlow<Boolean> = _isGeneratingChat.asStateFlow()

    private val _isGeneratingPlan = MutableStateFlow(false)
    val isGeneratingPlan: StateFlow<Boolean> = _isGeneratingPlan.asStateFlow()

    private val _executingPlanId = MutableStateFlow<String?>(null)
    val executingPlanId: StateFlow<String?> = _executingPlanId.asStateFlow()

    private val _processingApprovalId = MutableStateFlow<String?>(null)
    val processingApprovalId: StateFlow<String?> = _processingApprovalId.asStateFlow()

    private val _bannerError = MutableStateFlow<String?>(null)
    val bannerError: StateFlow<String?> = _bannerError.asStateFlow()

    private val _bannerNotice = MutableStateFlow<String?>(null)
    val bannerNotice: StateFlow<String?> = _bannerNotice.asStateFlow()

    val messagesState: StateFlow<StreamUiState<List<ChatMessage>>> =
        dataStore.observeMessages(currentUserId).toSafeUiState("Failed to load conversation")

    val memoriesState: StateFlow<StreamUiState<List<PersonalMemory>>> =
        dataStore.observeMemories(currentUserId).toSafeUiState("Failed to load memories")

    val plansState: StateFlow<StreamUiState<List<TaskPlan>>> =
        dataStore.observePlans(currentUserId).toSafeUiState("Failed to load task plans")

    val approvalsState: StateFlow<StreamUiState<List<ApprovalRequest>>> =
        dataStore.observeApprovals(currentUserId).toSafeUiState("Failed to load approvals")

    val eventsState: StateFlow<StreamUiState<List<CalendarEvent>>> =
        dataStore.observeEvents(currentUserId).toSafeUiState("Failed to load events")

    val remindersState: StateFlow<StreamUiState<List<ReminderItem>>> =
        dataStore.observeReminders(currentUserId).toSafeUiState("Failed to load reminders")

    init {
        initializeUserProfile()
        observeLocalPreferences()
    }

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

    private fun observeLocalPreferences() {
        viewModelScope.launch {
            localPrefs.voicePersonalityFlow.collect { personality ->
                _voicePersonality.value = personality
                voiceManager.setVoicePersonality(personality)
            }
        }
        viewModelScope.launch {
            localPrefs.securityPrefsFlow.collect { prefs ->
                _securityPrefs.value = prefs
            }
        }
        viewModelScope.launch {
            localPrefs.weatherCityFlow.collect { city ->
                _weatherCity.value = city
                loadWeather(city)
            }
        }
    }

    private fun loadWeather(city: String) {
        viewModelScope.launch {
            _weather.value = _weather.value.copy(isLoading = true)
            _weather.value = weatherService.fetchWeatherForCity(city)
        }
    }

    fun refreshWeather() {
        loadWeather(_weatherCity.value)
    }

    fun setWeatherCity(city: String) {
        val clean = city.trim()
        if (clean.isEmpty()) return
        _weatherCity.value = clean
        viewModelScope.launch {
            localPrefs.setWeatherCity(clean)
            loadWeather(clean)
        }
    }

    fun setFaceRecognitionEnabled(enabled: Boolean) {
        _securityPrefs.value = _securityPrefs.value.copy(faceRecognitionEnabled = enabled)
        viewModelScope.launch {
            localPrefs.setFaceRecognitionEnabled(enabled)
        }
    }

    fun setBiometricAuthEnabled(enabled: Boolean) {
        _securityPrefs.value = _securityPrefs.value.copy(biometricAuthEnabled = enabled)
        viewModelScope.launch {
            localPrefs.setBiometricAuthEnabled(enabled)
        }
    }

    fun showNotice(message: String) {
        _bannerNotice.value = message
    }

    private fun initializeUserProfile() {
        viewModelScope.launch {
            dataStore.ensureUserProfile(currentUserId, currentUserName)
            dataStore.observeUserProfile(currentUserId)
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    Log.w(TAG, "Profile observation error", firestoreError ?: error)
                }
                .collect { profile ->
                    if (profile != null) {
                        val lang = AppLanguage.fromCode(profile.preferredLanguage)
                        _language.value = lang
                        _ttsAutoSpeak.value = profile.ttsAutoSpeak
                        voiceManager.setLanguage(lang)
                    }
                }
        }
    }

    fun setLanguage(newLanguage: AppLanguage) {
        _language.value = newLanguage
        voiceManager.setLanguage(newLanguage)
        viewModelScope.launch {
            dataStore.updatePreferences(currentUserId, newLanguage.code, _ttsAutoSpeak.value)
        }
    }

    fun setAutoSpeakEnabled(enabled: Boolean) {
        _ttsAutoSpeak.value = enabled
        if (!enabled) voiceManager.stopSpeaking()
        viewModelScope.launch {
            dataStore.updatePreferences(currentUserId, _language.value.code, enabled)
        }
    }

    fun setVoicePersonality(personality: VoicePersonality) {
        _voicePersonality.value = personality
        voiceManager.setVoicePersonality(personality)
        viewModelScope.launch {
            localPrefs.setVoicePersonality(personality)
        }
    }

    fun clearBannerError() {
        _bannerError.value = null
    }

    fun clearBannerNotice() {
        _bannerNotice.value = null
    }

    fun clearVoiceStatus() {
        voiceManager.clearStatusMessage()
    }

    fun speakText(text: String) {
        voiceManager.setLanguage(_language.value)
        voiceManager.setVoicePersonality(_voicePersonality.value)
        voiceManager.speak(text)
    }

    fun stopSpeaking() {
        voiceManager.stopSpeaking()
    }

    fun startVoiceListening(onTranscript: (String) -> Unit) {
        voiceManager.startListening(_language.value, onTranscript)
    }

    fun stopVoiceListening() {
        voiceManager.stopListening()
    }

    fun sendChatMessage(rawText: String, source: InputSource = InputSource.TEXT) {
        val text = rawText.trim()
        if (text.isEmpty() || _isGeneratingChat.value) return

        val langCode = detectInputLanguageOrDefault(text, _language.value)

        viewModelScope.launch {
            _bannerError.value = null
            _isGeneratingChat.value = true
            _streamingReply.value = ""

            val saveUserResult = dataStore.addMessage(
                userId = currentUserId,
                role = MessageRole.USER,
                content = text,
                language = langCode,
                inputSource = source
            )
            if (saveUserResult.isFailure) {
                _isGeneratingChat.value = false
                _streamingReply.value = null
                _bannerError.value = saveUserResult.exceptionOrNull()?.localizedMessage
                    ?: "Failed to save message."
                return@launch
            }

            // Check safe local Android app-launcher commands first (e.g. "open youtube", "open calculator")
            when (val localCmd = AppCommandLauncher.tryHandleOpenCommand(appContext, text)) {
                is LocalCommandResult.Executed -> {
                    val reply = if (langCode == "bn") localCmd.replyBn else localCmd.replyEn
                    dataStore.addMessage(
                        userId = currentUserId,
                        role = MessageRole.ASSISTANT,
                        content = reply,
                        language = langCode,
                        inputSource = InputSource.AGENT
                    )
                    if (_ttsAutoSpeak.value) {
                        voiceManager.setLanguage(AppLanguage.fromCode(langCode))
                        voiceManager.setVoicePersonality(_voicePersonality.value)
                        voiceManager.speak(reply)
                    }
                    _streamingReply.value = null
                    _isGeneratingChat.value = false
                    return@launch
                }

                is LocalCommandResult.Unavailable -> {
                    val reply = if (langCode == "bn") localCmd.replyBn else localCmd.replyEn
                    dataStore.addMessage(
                        userId = currentUserId,
                        role = MessageRole.ASSISTANT,
                        content = reply,
                        language = langCode,
                        inputSource = InputSource.AGENT
                    )
                    if (_ttsAutoSpeak.value) {
                        voiceManager.setLanguage(AppLanguage.fromCode(langCode))
                        voiceManager.setVoicePersonality(_voicePersonality.value)
                        voiceManager.speak(reply)
                    }
                    _streamingReply.value = null
                    _isGeneratingChat.value = false
                    return@launch
                }

                LocalCommandResult.NotLocalCommand -> Unit
            }

            val currentMessages = (messagesState.value as? StreamUiState.Success)?.data.orEmpty()
            val currentMemories = (memoriesState.value as? StreamUiState.Success)?.data.orEmpty()

            try {
                var finalReply = ""
                aiService.streamChatReply(
                    userPrompt = text,
                    history = currentMessages,
                    memories = currentMemories,
                    languageCode = langCode
                ).collect { partial ->
                    finalReply = partial
                    _streamingReply.value = partial
                }

                if (finalReply.isNotBlank()) {
                    dataStore.addMessage(
                        userId = currentUserId,
                        role = MessageRole.ASSISTANT,
                        content = finalReply,
                        language = langCode,
                        inputSource = InputSource.AGENT
                    )
                    if (_ttsAutoSpeak.value) {
                        voiceManager.setLanguage(AppLanguage.fromCode(langCode))
                        voiceManager.setVoicePersonality(_voicePersonality.value)
                        voiceManager.speak(finalReply)
                    }
                } else {
                    _bannerError.value = "RC received an empty response. Please try again."
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Chat streaming failed", e)
                _bannerError.value = e.localizedMessage ?: "AI inference failed. Check network and retry."
            } finally {
                _streamingReply.value = null
                _isGeneratingChat.value = false
            }
        }
    }

    fun clearChatHistory() {
        viewModelScope.launch {
            val result = dataStore.clearMessages(currentUserId)
            if (result.isFailure) {
                _bannerError.value = result.exceptionOrNull()?.localizedMessage ?: "Failed to clear chat."
            }
        }
    }

    // --- TODAY'S EVENTS ---

    fun addEvent(title: String, timeLabel: String, notes: String = "") {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return
        val dateKey = telemetry.value.todayDateKey.ifBlank { "today" }
        viewModelScope.launch {
            val result = dataStore.addEvent(
                userId = currentUserId,
                title = cleanTitle,
                timeLabel = timeLabel.trim().ifBlank { "All day" },
                dateKey = dateKey,
                notes = notes.trim()
            )
            result.fold(
                onSuccess = {
                    _bannerNotice.value = if (_language.value == AppLanguage.BENGALI) {
                        "আজকের ইভেন্ট যোগ হয়েছে।"
                    } else {
                        "Event added to Today's Schedule."
                    }
                },
                onFailure = { err ->
                    _bannerError.value = err.localizedMessage ?: "Failed to add event."
                }
            )
        }
    }

    fun deleteEvent(event: CalendarEvent) {
        viewModelScope.launch {
            val result = dataStore.deleteEvent(currentUserId, event.id)
            if (result.isFailure) {
                _bannerError.value = result.exceptionOrNull()?.localizedMessage ?: "Failed to remove event."
            }
        }
    }

    // --- REMINDERS ---

    fun addReminder(title: String, timeLabel: String = "") {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return
        viewModelScope.launch {
            val result = dataStore.addReminder(
                userId = currentUserId,
                title = cleanTitle,
                timeLabel = timeLabel.trim()
            )
            result.fold(
                onSuccess = {
                    _bannerNotice.value = if (_language.value == AppLanguage.BENGALI) {
                        "নতুন রিমাইন্ডার সংরক্ষিত হয়েছে।"
                    } else {
                        "Reminder saved."
                    }
                },
                onFailure = { err ->
                    _bannerError.value = err.localizedMessage ?: "Failed to add reminder."
                }
            )
        }
    }

    fun toggleReminder(reminder: ReminderItem) {
        viewModelScope.launch {
            val result = dataStore.toggleReminderCompleted(
                userId = currentUserId,
                reminderId = reminder.id,
                completed = !reminder.completed
            )
            if (result.isFailure) {
                _bannerError.value = result.exceptionOrNull()?.localizedMessage ?: "Failed to update reminder."
            }
        }
    }

    fun deleteReminder(reminder: ReminderItem) {
        viewModelScope.launch {
            val result = dataStore.deleteReminder(currentUserId, reminder.id)
            if (result.isFailure) {
                _bannerError.value = result.exceptionOrNull()?.localizedMessage ?: "Failed to delete reminder."
            }
        }
    }

    // --- AUTONOMOUS PLANNER ---

    fun generateTaskPlan(rawGoal: String, onCreated: () -> Unit = {}) {
        val goal = rawGoal.trim()
        if (goal.isEmpty() || _isGeneratingPlan.value) return
        val langCode = detectInputLanguageOrDefault(goal, _language.value)

        viewModelScope.launch {
            _bannerError.value = null
            _isGeneratingPlan.value = true
            try {
                val memories = (memoriesState.value as? StreamUiState.Success)?.data.orEmpty()
                val result = agentEngine.createPlanFromGoal(
                    userId = currentUserId,
                    goal = goal,
                    memories = memories,
                    languageCode = langCode
                )
                result.fold(
                    onSuccess = {
                        _bannerNotice.value = if (_language.value == AppLanguage.BENGALI) {
                            "নতুন টাস্ক প্ল্যান তৈরি হয়েছে।"
                        } else {
                            "Autonomous task plan generated and ready."
                        }
                        onCreated()
                    },
                    onFailure = { err ->
                        _bannerError.value = err.localizedMessage ?: "Failed to generate task plan."
                    }
                )
            } finally {
                _isGeneratingPlan.value = false
            }
        }
    }

    fun runTaskPlan(plan: TaskPlan) {
        if (_executingPlanId.value != null) return
        viewModelScope.launch {
            _bannerError.value = null
            _executingPlanId.value = plan.id
            try {
                val result = agentEngine.executePlan(
                    userId = currentUserId,
                    plan = plan,
                    languageCode = _language.value.code
                )
                result.fold(
                    onSuccess = { report -> _bannerNotice.value = report },
                    onFailure = { err ->
                        _bannerError.value = err.localizedMessage ?: "Plan execution failed."
                    }
                )
            } finally {
                _executingPlanId.value = null
            }
        }
    }

    fun cancelTaskPlan(plan: TaskPlan) {
        viewModelScope.launch {
            val note = if (_language.value == AppLanguage.BENGALI) {
                "ব্যবহারকারী কর্তৃক পরিকল্পনা বাতিল করা হয়েছে।"
            } else {
                "Cancelled by user."
            }
            val result = dataStore.cancelPlan(currentUserId, plan.id, note)
            if (result.isFailure) {
                _bannerError.value = result.exceptionOrNull()?.localizedMessage ?: "Unable to cancel plan."
            }
        }
    }

    fun deleteTaskPlan(plan: TaskPlan) {
        viewModelScope.launch {
            val result = dataStore.deletePlan(currentUserId, plan.id)
            if (result.isFailure) {
                _bannerError.value = result.exceptionOrNull()?.localizedMessage ?: "Unable to remove plan."
            }
        }
    }

    // --- PERSONAL MEMORY ---

    fun addPersonalMemory(
        title: String,
        content: String,
        category: MemoryCategory,
        pinned: Boolean
    ) {
        viewModelScope.launch {
            val result = dataStore.addMemory(
                userId = currentUserId,
                title = title,
                content = content,
                category = category,
                source = "USER",
                pinned = pinned
            )
            result.fold(
                onSuccess = {
                    _bannerNotice.value = if (_language.value == AppLanguage.BENGALI) {
                        "ব্যক্তিগত মেমরি সংরক্ষিত হয়েছে।"
                    } else {
                        "Personal memory saved."
                    }
                },
                onFailure = { err ->
                    _bannerError.value = err.localizedMessage ?: "Failed to save memory."
                }
            )
        }
    }

    fun updatePersonalMemory(
        memoryId: String,
        title: String,
        content: String,
        category: MemoryCategory,
        pinned: Boolean
    ) {
        viewModelScope.launch {
            val result = dataStore.updateMemory(
                userId = currentUserId,
                memoryId = memoryId,
                title = title,
                content = content,
                category = category,
                pinned = pinned
            )
            if (result.isFailure) {
                _bannerError.value = result.exceptionOrNull()?.localizedMessage ?: "Failed to update memory."
            }
        }
    }

    fun toggleMemoryPin(memory: PersonalMemory) {
        viewModelScope.launch {
            val result = dataStore.toggleMemoryPin(currentUserId, memory.id, !memory.pinned)
            if (result.isFailure) {
                _bannerError.value = result.exceptionOrNull()?.localizedMessage ?: "Failed to update pin."
            }
        }
    }

    fun deletePersonalMemory(memory: PersonalMemory) {
        viewModelScope.launch {
            val result = dataStore.deleteMemory(currentUserId, memory.id)
            if (result.isFailure) {
                _bannerError.value = result.exceptionOrNull()?.localizedMessage ?: "Failed to delete memory."
            }
        }
    }

    // --- SAFETY APPROVALS ---

    fun decideApproval(approval: ApprovalRequest, approved: Boolean, decisionNote: String) {
        if (_processingApprovalId.value != null) return
        viewModelScope.launch {
            _bannerError.value = null
            _processingApprovalId.value = approval.id
            try {
                val result = agentEngine.processApprovalDecision(
                    userId = currentUserId,
                    approval = approval,
                    approved = approved,
                    decisionNote = decisionNote,
                    languageCode = _language.value.code
                )
                result.fold(
                    onSuccess = { report -> _bannerNotice.value = report },
                    onFailure = { err ->
                        _bannerError.value = err.localizedMessage ?: "Failed to process approval."
                    }
                )
            } finally {
                _processingApprovalId.value = null
            }
        }
    }

    private fun detectInputLanguageOrDefault(text: String, fallback: AppLanguage): String {
        val hasBengaliScript = text.any { ch -> ch in '\u0980'..'\u09FF' }
        return if (hasBengaliScript) AppLanguage.BENGALI.code else fallback.code
    }

    override fun onCleared() {
        super.onCleared()
        voiceManager.release()
    }
}
