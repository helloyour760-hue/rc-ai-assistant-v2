package com.example

import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.MovieCreation
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.core.AppLanguage
import com.example.core.configureAppCheck
import com.example.core.jarvisCopyFor
import com.example.data.local.LocalPreferencesStore
import com.example.data.model.ApprovalStatus
import com.example.data.model.VideoFormat
import com.example.data.repository.FirestoreEcosystemRepository
import com.example.data.repository.FirestoreJarvisRepository
import com.example.domain.agent.ChatExporter
import com.example.domain.agent.JarvisAiService
import com.example.domain.coding.CodingAgentService
import com.example.domain.research.ResearchEngineService
import com.example.domain.telemetry.DeviceTelemetryProvider
import com.example.domain.telemetry.WeatherService
import com.example.domain.video.VideoProductionOrchestrator
import com.example.domain.voice.JarvisVoiceManager
import com.example.ui.EcosystemViewModel
import com.example.ui.JarvisViewModel
import com.example.ui.StreamUiState
import com.example.ui.auth.JarvisAuthScreen
import com.example.ui.auth.signOutJarvis
import com.example.ui.components.ChatsDrawerOverlay
import com.example.ui.components.JarvisBootOverlay
import com.example.ui.components.JarvisControlCenterDialog
import com.example.ui.components.JarvisTopHeader
import com.example.ui.components.RcSecurityLockOverlay
import com.example.ui.screens.AgentsHubScreen
import com.example.ui.screens.AgentsSubTab
import com.example.ui.screens.AssistantScreen
import com.example.ui.screens.ResearchWorkspaceScreen
import com.example.ui.screens.VaultHubScreen
import com.example.ui.screens.VaultSubTab
import com.example.ui.screens.VideoStudioScreen
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.DeepAbyss
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.JarvisTheme
import com.example.ui.theme.MidnightNavy
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusCrimson
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

const val ROUTE_ASSISTANT = "assistant"
const val ROUTE_AGENTS = "agents"
const val ROUTE_STUDIO = "studio"
const val ROUTE_RESEARCH = "research"
const val ROUTE_VAULT = "vault"

private data class JarvisNavDestination(
    val route: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val VIDEO_COMMAND_PATTERNS = listOf(
    Regex("(?:rc[,\\s]+)?(?:create|make|produce|generate)\\s+(?:a\\s+)?(?:complete\\s+)?(?:youtube\\s+|shorts\\s+|reels\\s+|tiktok\\s+)?video\\s+(?:about|on)\\s+(.+)", RegexOption.IGNORE_CASE),
    Regex("(?:ভিডিও\\s+বানাও|ইউটিউব\\s+ভিডিও\\s+তৈরি\\s+করো|ভিডিও\\s+তৈরি\\s+করো)\\s*[:\\-]?\\s*(.+)", RegexOption.IGNORE_CASE)
)

private fun extractVideoStudioCommand(rawText: String): Pair<String, VideoFormat>? {
    val trimmed = rawText.trim()
    for (pattern in VIDEO_COMMAND_PATTERNS) {
        val match = pattern.find(trimmed)
        if (match != null) {
            val topic = match.groupValues.getOrNull(1)?.trim().orEmpty()
            if (topic.length >= 2) {
                val lower = trimmed.lowercase()
                val format = when {
                    "shorts" in lower || "শর্টস" in lower -> VideoFormat.YOUTUBE_SHORTS
                    "reel" in lower || "রিলস" in lower -> VideoFormat.FACEBOOK_REELS
                    "tiktok" in lower || "টিকটক" in lower -> VideoFormat.TIKTOK
                    "documentary" in lower || "ডকুমেন্টারি" in lower -> VideoFormat.DOCUMENTARY
                    "story" in lower || "গল্প" in lower -> VideoFormat.STORYTELLING
                    else -> VideoFormat.YOUTUBE_LONG
                }
                return topic to format
            }
        }
    }
    return null
}

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Mandatory Firebase App Check configuration with launch intent before any UI or Firebase calls
        configureAppCheck(this, intent)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )

        setContent {
            JarvisTheme {
                JarvisAppRoot()
            }
        }
    }
}

@Composable
private fun JarvisAppRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            currentUser = firebaseAuth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose {
            Firebase.auth.removeAuthStateListener(listener)
        }
    }

    val signedInUser = currentUser
    if (signedInUser == null) {
        JarvisAuthScreen(
            onAuthSuccess = { currentUser = Firebase.auth.currentUser }
        )
    } else {
        val uid = signedInUser.uid
        val displayName = signedInUser.displayName ?: signedInUser.email?.substringBefore("@") ?: "Commander"
        key(uid) {
            JarvisWorkspace(
                currentUserId = uid,
                currentUserName = displayName
            )
        }
    }
}

@Composable
private fun JarvisWorkspace(
    currentUserId: String,
    currentUserName: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: JarvisViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                val repo = FirestoreJarvisRepository(db)
                val ecoRepo = FirestoreEcosystemRepository(db)
                val researchService = ResearchEngineService()
                val aiService = JarvisAiService()
                val voiceManager = JarvisVoiceManager(app.applicationContext)
                val telemetryProvider = DeviceTelemetryProvider(app.applicationContext)
                val weatherService = WeatherService()
                val localPrefs = LocalPreferencesStore(app.applicationContext)
                JarvisViewModel(
                    appContext = app.applicationContext,
                    dataStore = repo,
                    aiService = aiService,
                    voiceManager = voiceManager,
                    telemetryProvider = telemetryProvider,
                    weatherService = weatherService,
                    localPrefs = localPrefs,
                    currentUserId = currentUserId,
                    currentUserName = currentUserName,
                    ecosystemStore = ecoRepo,
                    groundedResearchRunner = { query, lang ->
                        researchService.runCompactToolSearch(query, lang)
                    }
                )
            }
        }
    )

    val ecosystemViewModel: EcosystemViewModel = viewModel(
        key = "eco_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                val ecoRepo = FirestoreEcosystemRepository(db)
                val jarvisRepo = FirestoreJarvisRepository(db)
                val researchService = ResearchEngineService()
                val codingService = CodingAgentService()
                val videoOrchestrator = VideoProductionOrchestrator(
                    context = app.applicationContext,
                    ecosystemStore = ecoRepo,
                    researchService = researchService
                )
                EcosystemViewModel(
                    appContext = app.applicationContext,
                    ecosystemStore = ecoRepo,
                    jarvisStore = jarvisRepo,
                    researchService = researchService,
                    codingService = codingService,
                    videoOrchestrator = videoOrchestrator,
                    currentUserId = currentUserId
                )
            }
        }
    )

    val language by viewModel.language.collectAsStateWithLifecycle()
    val ttsAutoSpeak by viewModel.ttsAutoSpeak.collectAsStateWithLifecycle()
    val voicePersonality by viewModel.voicePersonality.collectAsStateWithLifecycle()
    val securityPrefs by viewModel.securityPrefs.collectAsStateWithLifecycle()
    val weatherCity by viewModel.weatherCity.collectAsStateWithLifecycle()
    val weather by viewModel.weather.collectAsStateWithLifecycle()
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val messagesState by viewModel.messagesState.collectAsStateWithLifecycle()
    val memoriesState by viewModel.memoriesState.collectAsStateWithLifecycle()
    val plansState by viewModel.plansState.collectAsStateWithLifecycle()
    val approvalsState by viewModel.approvalsState.collectAsStateWithLifecycle()
    val eventsState by viewModel.eventsState.collectAsStateWithLifecycle()
    val remindersState by viewModel.remindersState.collectAsStateWithLifecycle()
    val streamingReply by viewModel.streamingReply.collectAsStateWithLifecycle()
    val isGeneratingChat by viewModel.isGeneratingChat.collectAsStateWithLifecycle()
    val isGeneratingPlan by viewModel.isGeneratingPlan.collectAsStateWithLifecycle()
    val executingPlanId by viewModel.executingPlanId.collectAsStateWithLifecycle()
    val processingApprovalId by viewModel.processingApprovalId.collectAsStateWithLifecycle()
    val bannerError by viewModel.bannerError.collectAsStateWithLifecycle()
    val bannerNotice by viewModel.bannerNotice.collectAsStateWithLifecycle()
    val voiceState by viewModel.voiceState.collectAsStateWithLifecycle()

    val executionLogsState by ecosystemViewModel.executionLogsState.collectAsStateWithLifecycle()
    val videoProjectsState by ecosystemViewModel.videoProjectsState.collectAsStateWithLifecycle()
    val researchReportsState by ecosystemViewModel.researchReportsState.collectAsStateWithLifecycle()
    val codeProjectsState by ecosystemViewModel.codeProjectsState.collectAsStateWithLifecycle()
    val customToolsState by ecosystemViewModel.customToolsState.collectAsStateWithLifecycle()
    val videoProgress by ecosystemViewModel.videoProgress.collectAsStateWithLifecycle()
    val prefilledVideoTopic by ecosystemViewModel.prefilledVideoTopic.collectAsStateWithLifecycle()
    val isResearching by ecosystemViewModel.isResearching.collectAsStateWithLifecycle()
    val isGeneratingCode by ecosystemViewModel.isGeneratingCode.collectAsStateWithLifecycle()
    val debuggingProjectId by ecosystemViewModel.debuggingProjectId.collectAsStateWithLifecycle()
    val testingToolId by ecosystemViewModel.testingToolId.collectAsStateWithLifecycle()
    val ecoError by ecosystemViewModel.statusError.collectAsStateWithLifecycle()
    val ecoNotice by ecosystemViewModel.statusNotice.collectAsStateWithLifecycle()

    var showBootSequence by rememberSaveable { mutableStateOf(true) }
    var isSecurityUnlocked by rememberSaveable { mutableStateOf(false) }
    var showChatsDrawer by rememberSaveable { mutableStateOf(false) }
    var showControlCenter by rememberSaveable { mutableStateOf(false) }
    var activeAgentsSubTab by rememberSaveable { mutableStateOf(AgentsSubTab.DIRECTORY) }
    var activeVaultSubTab by rememberSaveable { mutableStateOf(VaultSubTab.MEMORY) }

    val copy = remember(language) { jarvisCopyFor(language) }
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_ASSISTANT

    val pendingApprovalsCount = remember(approvalsState) {
        (approvalsState as? StreamUiState.Success)?.data?.count {
            ApprovalStatus.safeValueOf(it.status) == ApprovalStatus.PENDING
        } ?: 0
    }

    val messagesList = (messagesState as? StreamUiState.Success)?.data.orEmpty()
    val memoriesCount = (memoriesState as? StreamUiState.Success)?.data?.size ?: 0
    val plansCount = (plansState as? StreamUiState.Success)?.data?.size ?: 0

    val destinations = remember {
        listOf(
            JarvisNavDestination(ROUTE_ASSISTANT, Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome),
            JarvisNavDestination(ROUTE_AGENTS, Icons.Filled.Hub, Icons.Outlined.Hub),
            JarvisNavDestination(ROUTE_STUDIO, Icons.Filled.MovieCreation, Icons.Outlined.MovieCreation),
            JarvisNavDestination(ROUTE_RESEARCH, Icons.Filled.Public, Icons.Outlined.Public),
            JarvisNavDestination(ROUTE_VAULT, Icons.Filled.Shield, Icons.Outlined.Shield)
        )
    }

    fun labelForRoute(route: String): String = when (route) {
        ROUTE_ASSISTANT -> if (language == AppLanguage.BENGALI) "হুড" else "HUD"
        ROUTE_AGENTS -> if (language == AppLanguage.BENGALI) "এজেন্ট" else "Agents"
        ROUTE_STUDIO -> if (language == AppLanguage.BENGALI) "স্টুডিও" else "Studio"
        ROUTE_RESEARCH -> if (language == AppLanguage.BENGALI) "রিসার্চ" else "Research"
        ROUTE_VAULT -> if (language == AppLanguage.BENGALI) "ভল্ট" else "Vault"
        else -> "HUD"
    }

    fun navigateToTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    val activeError = bannerError ?: ecoError
    val activeNotice = bannerNotice ?: ecoNotice

    val statusColor = when {
        voiceState.listening -> ElectricCyan
        isGeneratingChat || isGeneratingPlan || executingPlanId != null || videoProgress.isRunning || isResearching || isGeneratingCode -> StatusAmber
        else -> StatusEmerald
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DeepAbyss)
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavigationRail = maxWidth >= 700.dp

            Scaffold(
                containerColor = DeepAbyss,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                topBar = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(DeepAbyss)
                            .statusBarsPadding()
                    ) {
                        JarvisTopHeader(
                            telemetry = telemetry,
                            weather = weather,
                            language = language,
                            statusColor = statusColor,
                            onWeatherClick = { showControlCenter = true },
                            onLanguageSelected = { viewModel.setLanguage(it) },
                            onOpenControlCenter = { showControlCenter = true }
                        )

                        AnimatedVisibility(visible = activeError != null) {
                            FeedbackBanner(
                                message = activeError.orEmpty(),
                                accentColor = StatusCrimson,
                                onDismiss = {
                                    viewModel.clearBannerError()
                                    ecosystemViewModel.clearError()
                                }
                            )
                        }

                        AnimatedVisibility(visible = activeNotice != null) {
                            FeedbackBanner(
                                message = activeNotice.orEmpty(),
                                accentColor = ElectricCyan,
                                onDismiss = {
                                    viewModel.clearBannerNotice()
                                    ecosystemViewModel.clearNotice()
                                }
                            )
                        }
                    }
                },
                bottomBar = {
                    if (!useNavigationRail) {
                        NavigationBar(
                            containerColor = Color(0xFF040914),
                            windowInsets = WindowInsets.navigationBars
                        ) {
                            destinations.forEach { dest ->
                                val selected = currentRoute == dest.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateToTab(dest.route) },
                                    icon = {
                                        NavTabIcon(
                                            dest = dest,
                                            selected = selected,
                                            pendingApprovalsCount = pendingApprovalsCount,
                                            label = labelForRoute(dest.route)
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = labelForRoute(dest.route),
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = ElectricCyan,
                                        selectedTextColor = ElectricCyan,
                                        indicatorColor = CyanContainer,
                                        unselectedIconColor = TextSecondary,
                                        unselectedTextColor = TextSecondary
                                    ),
                                    modifier = Modifier.testTag("nav_${dest.route}")
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useNavigationRail) {
                        NavigationRail(
                            containerColor = Color(0xFF040914),
                            modifier = Modifier.fillMaxHeight()
                        ) {
                            destinations.forEach { dest ->
                                val selected = currentRoute == dest.route
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateToTab(dest.route) },
                                    icon = {
                                        NavTabIcon(
                                            dest = dest,
                                            selected = selected,
                                            pendingApprovalsCount = pendingApprovalsCount,
                                            label = labelForRoute(dest.route)
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = labelForRoute(dest.route),
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = ElectricCyan,
                                        selectedTextColor = ElectricCyan,
                                        indicatorColor = CyanContainer,
                                        unselectedIconColor = TextSecondary,
                                        unselectedTextColor = TextSecondary
                                    ),
                                    modifier = Modifier.testTag("nav_${dest.route}")
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f)) {
                        NavHost(
                            navController = navController,
                            startDestination = ROUTE_ASSISTANT
                        ) {
                            composable(ROUTE_ASSISTANT) {
                                AssistantScreen(
                                    copy = copy,
                                    language = language,
                                    userName = currentUserName,
                                    telemetry = telemetry,
                                    voicePersonality = voicePersonality,
                                    messagesState = messagesState,
                                    plansState = plansState,
                                    eventsState = eventsState,
                                    remindersState = remindersState,
                                    pendingApprovalsCount = pendingApprovalsCount,
                                    streamingReply = streamingReply,
                                    isGeneratingChat = isGeneratingChat,
                                    voiceState = voiceState,
                                    onSendMessage = { text, source ->
                                        val videoCmd = extractVideoStudioCommand(text)
                                        if (videoCmd != null && !videoProgress.isRunning) {
                                            val (topic, fmt) = videoCmd
                                            ecosystemViewModel.prefillVideoTopic(topic)
                                            ecosystemViewModel.startVideoProduction(
                                                topic = topic,
                                                format = fmt,
                                                aspectRatio = fmt.defaultAspectRatio,
                                                durationSeconds = fmt.defaultDurationSeconds,
                                                languageCode = language.code,
                                                voicePersonality = voicePersonality
                                            )
                                            navigateToTab(ROUTE_STUDIO)
                                        } else {
                                            viewModel.sendChatMessage(text, source)
                                        }
                                    },
                                    onCreatePlanFromText = { text ->
                                        viewModel.generateTaskPlan(text) {
                                            activeAgentsSubTab = AgentsSubTab.MISSIONS
                                            navigateToTab(ROUTE_AGENTS)
                                        }
                                    },
                                    onStartVoice = { onTranscript -> viewModel.startVoiceListening(onTranscript) },
                                    onStopVoice = { viewModel.stopVoiceListening() },
                                    onSpeakText = { text -> viewModel.speakText(text) },
                                    onStopSpeaking = { viewModel.stopSpeaking() },
                                    onClearHistory = { viewModel.clearChatHistory() },
                                    onExportChat = {
                                        val exported = ChatExporter.exportChatViaShareSheet(context, messagesList)
                                        if (!exported) {
                                            viewModel.showNotice(
                                                if (language == AppLanguage.BENGALI) {
                                                    "এক্সপোর্ট করার জন্য কোনো চ্যাট নেই।"
                                                } else {
                                                    "No messages available to export yet."
                                                }
                                            )
                                        }
                                    },
                                    onAddEvent = { title, timeLabel -> viewModel.addEvent(title, timeLabel) },
                                    onDeleteEvent = { event -> viewModel.deleteEvent(event) },
                                    onAddReminder = { title, timeLabel -> viewModel.addReminder(title, timeLabel) },
                                    onToggleReminder = { reminder -> viewModel.toggleReminder(reminder) },
                                    onDeleteReminder = { reminder -> viewModel.deleteReminder(reminder) },
                                    onOpenChatsDrawer = { showChatsDrawer = true },
                                    onOpenControlCenter = { showControlCenter = true },
                                    onOpenPlanner = {
                                        activeAgentsSubTab = AgentsSubTab.MISSIONS
                                        navigateToTab(ROUTE_AGENTS)
                                    },
                                    onOpenApprovals = {
                                        activeVaultSubTab = VaultSubTab.APPROVALS
                                        navigateToTab(ROUTE_VAULT)
                                    },
                                    onDismissVoiceStatus = { viewModel.clearVoiceStatus() }
                                )
                            }

                            composable(ROUTE_AGENTS) {
                                AgentsHubScreen(
                                    copy = copy,
                                    language = language,
                                    activeSubTab = activeAgentsSubTab,
                                    onSelectSubTab = { activeAgentsSubTab = it },
                                    plansState = plansState,
                                    executionLogsState = executionLogsState,
                                    codeProjectsState = codeProjectsState,
                                    videoProjectsState = videoProjectsState,
                                    researchReportsState = researchReportsState,
                                    isGeneratingPlan = isGeneratingPlan,
                                    executingPlanId = executingPlanId,
                                    isGeneratingCode = isGeneratingCode,
                                    debuggingProjectId = debuggingProjectId,
                                    onGeneratePlan = { goal -> viewModel.generateTaskPlan(goal) },
                                    onRunPlan = { plan -> viewModel.runTaskPlan(plan) },
                                    onCancelPlan = { plan -> viewModel.cancelTaskPlan(plan) },
                                    onDeletePlan = { plan -> viewModel.deleteTaskPlan(plan) },
                                    onClearLogs = { ecosystemViewModel.clearExecutionLogs() },
                                    onGenerateCode = { platform, prompt ->
                                        ecosystemViewModel.generateCodeProject(platform, prompt, language.code)
                                    },
                                    onDebugCode = { proj, issue ->
                                        ecosystemViewModel.debugCodeProject(proj, issue, language.code)
                                    },
                                    onExportCode = { proj -> ecosystemViewModel.exportCodeProject(proj) },
                                    onDeleteCode = { proj -> ecosystemViewModel.deleteCodeProject(proj) },
                                    onOpenStudio = { navigateToTab(ROUTE_STUDIO) },
                                    onOpenResearch = { navigateToTab(ROUTE_RESEARCH) },
                                    onOpenApprovals = {
                                        activeVaultSubTab = VaultSubTab.APPROVALS
                                        navigateToTab(ROUTE_VAULT)
                                    }
                                )
                            }

                            composable(ROUTE_STUDIO) {
                                VideoStudioScreen(
                                    language = language,
                                    voicePersonality = voicePersonality,
                                    prefilledTopic = prefilledVideoTopic,
                                    videoProjectsState = videoProjectsState,
                                    liveProgress = videoProgress,
                                    onStartProduction = { topic, fmt, ratio, dur, langCode, voice ->
                                        ecosystemViewModel.startVideoProduction(
                                            topic = topic,
                                            format = fmt,
                                            aspectRatio = ratio,
                                            durationSeconds = dur,
                                            languageCode = langCode,
                                            voicePersonality = voice
                                        )
                                    },
                                    onCancelProduction = { ecosystemViewModel.cancelVideoProduction() },
                                    onPlayVideo = { proj -> ecosystemViewModel.playRenderedVideo(proj) },
                                    onSaveToGallery = { proj -> ecosystemViewModel.saveVideoToGallery(proj) },
                                    onShareVideo = { proj -> ecosystemViewModel.shareRenderedVideo(proj) },
                                    onDeleteProject = { proj -> ecosystemViewModel.deleteVideoProject(proj) }
                                )
                            }

                            composable(ROUTE_RESEARCH) {
                                ResearchWorkspaceScreen(
                                    language = language,
                                    reportsState = researchReportsState,
                                    isResearching = isResearching,
                                    onRunResearch = { query, mode ->
                                        ecosystemViewModel.runGroundedResearch(query, mode, language.code)
                                    },
                                    onOpenUrl = { url -> ecosystemViewModel.openSourceUrl(url) },
                                    onDeleteReport = { report -> ecosystemViewModel.deleteResearchReport(report) }
                                )
                            }

                            composable(ROUTE_VAULT) {
                                VaultHubScreen(
                                    copy = copy,
                                    language = language,
                                    activeSubTab = activeVaultSubTab,
                                    onSelectSubTab = { activeVaultSubTab = it },
                                    pendingApprovalsCount = pendingApprovalsCount,
                                    memoriesState = memoriesState,
                                    approvalsState = approvalsState,
                                    customToolsState = customToolsState,
                                    processingApprovalId = processingApprovalId,
                                    testingToolId = testingToolId,
                                    onAddMemory = { title, content, cat, pinned ->
                                        viewModel.addPersonalMemory(title, content, cat, pinned)
                                    },
                                    onUpdateMemory = { id, title, content, cat, pinned ->
                                        viewModel.updatePersonalMemory(id, title, content, cat, pinned)
                                    },
                                    onTogglePinMemory = { mem -> viewModel.toggleMemoryPin(mem) },
                                    onDeleteMemory = { mem -> viewModel.deletePersonalMemory(mem) },
                                    onDecideApproval = { approval, approved, note ->
                                        viewModel.decideApproval(approval, approved, note)
                                    },
                                    onRegisterCustomTool = { name, display, desc, url, method, inSchema, outSchema, perm, req ->
                                        ecosystemViewModel.registerCustomTool(
                                            name, display, desc, url, method, inSchema, outSchema, perm, req
                                        )
                                    },
                                    onToggleCustomTool = { tool -> ecosystemViewModel.toggleCustomTool(tool) },
                                    onDeleteCustomTool = { tool -> ecosystemViewModel.deleteCustomTool(tool) },
                                    onTestCustomTool = { tool, payload ->
                                        ecosystemViewModel.invokeOrRequestCustomTool(tool, payload)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Slide-over Chats Drawer Overlay
        AnimatedVisibility(
            visible = showChatsDrawer,
            enter = slideInHorizontally(initialOffsetX = { -it }) + fadeIn(),
            exit = slideOutHorizontally(targetOffsetX = { -it }) + fadeOut()
        ) {
            ChatsDrawerOverlay(
                messages = messagesList,
                memoryCount = memoriesCount,
                planCount = plansCount,
                copy = copy,
                language = language,
                onSpeakText = { viewModel.speakText(it) },
                onCreatePlan = { text ->
                    viewModel.generateTaskPlan(text) {
                        activeAgentsSubTab = AgentsSubTab.MISSIONS
                        navigateToTab(ROUTE_AGENTS)
                    }
                },
                onClearAll = { viewModel.clearChatHistory() },
                onClose = { showChatsDrawer = false }
            )
        }

        // RC Control Center Modal Dialog
        if (showControlCenter) {
            JarvisControlCenterDialog(
                language = language,
                ttsAutoSpeak = ttsAutoSpeak,
                voicePersonality = voicePersonality,
                securityPrefs = securityPrefs,
                weatherCity = weatherCity,
                userName = currentUserName,
                onSelectLanguage = { viewModel.setLanguage(it) },
                onSetAutoSpeak = { viewModel.setAutoSpeakEnabled(it) },
                onSelectVoicePersonality = { viewModel.setVoicePersonality(it) },
                onSetFaceRecognition = { enabled ->
                    isSecurityUnlocked = true
                    viewModel.setFaceRecognitionEnabled(enabled)
                },
                onSetBiometricAuth = { enabled ->
                    isSecurityUnlocked = true
                    viewModel.setBiometricAuthEnabled(enabled)
                },
                onUpdateWeatherCity = { city -> viewModel.setWeatherCity(city) },
                onSignOut = {
                    signOutJarvis(credentialManager = credentialManager, scope = scope)
                },
                onDismiss = { showControlCenter = false }
            )
        }

        // RC Biometric / Face Security Lock Overlay when enabled
        val securityGateRequired = !showBootSequence &&
            !isSecurityUnlocked &&
            (securityPrefs.faceRecognitionEnabled || securityPrefs.biometricAuthEnabled)
        AnimatedVisibility(
            visible = securityGateRequired,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            RcSecurityLockOverlay(
                language = language,
                facePreferred = securityPrefs.faceRecognitionEnabled,
                onUnlocked = { isSecurityUnlocked = true }
            )
        }

        // R . C Boot Initialization Sequence Overlay
        AnimatedVisibility(
            visible = showBootSequence,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            JarvisBootOverlay(
                telemetry = telemetry,
                voiceState = voiceState,
                language = language,
                onBootComplete = { showBootSequence = false }
            )
        }
    }
}

@Composable
private fun NavTabIcon(
    dest: JarvisNavDestination,
    selected: Boolean,
    pendingApprovalsCount: Int,
    label: String
) {
    val iconVector = if (selected) dest.selectedIcon else dest.unselectedIcon
    if (dest.route == ROUTE_VAULT && pendingApprovalsCount > 0) {
        BadgedBox(
            badge = {
                Badge(
                    containerColor = StatusAmber,
                    contentColor = DeepAbyss
                ) {
                    Text(pendingApprovalsCount.toString())
                }
            }
        ) {
            Icon(imageVector = iconVector, contentDescription = label)
        }
    } else {
        Icon(imageVector = iconVector, contentDescription = label)
    }
}

@Composable
private fun FeedbackBanner(
    message: String,
    accentColor: Color,
    onDismiss: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MidnightNavy,
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.6f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = TextPrimary,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onDismiss) {
                Text("OK", color = accentColor)
            }
        }
    }
}
