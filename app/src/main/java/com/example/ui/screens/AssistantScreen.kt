package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayCircleOutline
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.core.AppLanguage
import com.example.core.JarvisCopy
import com.example.data.model.CalendarEvent
import com.example.data.model.ChatMessage
import com.example.data.model.InputSource
import com.example.data.model.MessageRole
import com.example.data.model.ReminderItem
import com.example.data.model.TaskPlan
import com.example.domain.telemetry.DeviceTelemetry
import com.example.domain.voice.VoiceEngineState
import com.example.domain.voice.VoicePersonality
import com.example.ui.StreamUiState
import com.example.ui.components.AddEventDialog
import com.example.ui.components.AddReminderDialog
import com.example.ui.components.JarvisPulseOrb
import com.example.ui.components.RemindersSection
import com.example.ui.components.TodaysEventsSection
import com.example.ui.theme.BorderGlow
import com.example.ui.theme.CobaltContainer
import com.example.ui.theme.CobaltPulse
import com.example.ui.theme.DeepAbyss
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.MidnightNavy
import com.example.ui.theme.NeonCyanGlow
import com.example.ui.theme.SlateBlueSurface
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusCoral
import com.example.ui.theme.StatusCrimson
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.StatusViolet
import com.example.ui.theme.SubtleDivider
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.util.Locale

@Composable
fun AssistantScreen(
    copy: JarvisCopy,
    language: AppLanguage,
    userName: String,
    telemetry: DeviceTelemetry,
    voicePersonality: VoicePersonality,
    messagesState: StreamUiState<List<ChatMessage>>,
    plansState: StreamUiState<List<TaskPlan>>,
    eventsState: StreamUiState<List<CalendarEvent>>,
    remindersState: StreamUiState<List<ReminderItem>>,
    pendingApprovalsCount: Int,
    streamingReply: String?,
    isGeneratingChat: Boolean,
    voiceState: VoiceEngineState,
    onSendMessage: (String, InputSource) -> Unit,
    onCreatePlanFromText: (String) -> Unit,
    onStartVoice: ((String) -> Unit) -> Unit,
    onStopVoice: () -> Unit,
    onSpeakText: (String) -> Unit,
    onStopSpeaking: () -> Unit,
    onClearHistory: () -> Unit,
    onExportChat: () -> Unit,
    onAddEvent: (title: String, timeLabel: String) -> Unit,
    onDeleteEvent: (CalendarEvent) -> Unit,
    onAddReminder: (title: String, timeLabel: String) -> Unit,
    onToggleReminder: (ReminderItem) -> Unit,
    onDeleteReminder: (ReminderItem) -> Unit,
    onOpenChatsDrawer: () -> Unit,
    onOpenControlCenter: () -> Unit,
    onOpenPlanner: () -> Unit,
    onOpenApprovals: () -> Unit,
    onDismissVoiceStatus: () -> Unit
) {
    val context = LocalContext.current
    var inputText by rememberSaveable { mutableStateOf("") }
    var permissionDeniedNotice by remember { mutableStateOf<String?>(null) }
    var showCompactTelemetry by rememberSaveable { mutableStateOf(false) }
    var showAddEventDialog by rememberSaveable { mutableStateOf(false) }
    var showAddReminderDialog by rememberSaveable { mutableStateOf(false) }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            permissionDeniedNotice = null
            onStartVoice { transcript ->
                onSendMessage(transcript, InputSource.VOICE)
            }
        } else {
            permissionDeniedNotice = copy.voicePermissionRequired
        }
    }

    val messages = (messagesState as? StreamUiState.Success)?.data.orEmpty()
    val plans = (plansState as? StreamUiState.Success)?.data.orEmpty()
    val events = (eventsState as? StreamUiState.Success)?.data.orEmpty()
    val reminders = (remindersState as? StreamUiState.Success)?.data.orEmpty()
    val isBn = language == AppLanguage.BENGALI

    fun triggerVoiceToggle() {
        if (voiceState.listening) {
            onStopVoice()
        } else {
            val hasPerm = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (hasPerm) {
                onStartVoice { transcript ->
                    onSendMessage(transcript, InputSource.VOICE)
                }
            } else {
                audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DeepAbyss)
    ) {
        // Voice / permission diagnostic banner
        val activeVoiceNotice = permissionDeniedNotice ?: voiceState.statusMessage
        AnimatedVisibility(visible = activeVoiceNotice != null) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = CobaltContainer,
                border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.55f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = activeVoiceNotice.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = {
                        permissionDeniedNotice = null
                        onDismissVoiceStatus()
                    }) {
                        Text("OK", color = ElectricCyan)
                    }
                }
            }
        }

        // Main Command Center Stage (3-Column on Wide/Tablet, Vertical Stacked HUD on Phone)
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            val isWideHud = maxWidth >= 760.dp

            if (isWideHud) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // LEFT PANEL: Greeting + Real System Stats + AI Configuration
                    SystemStatsPanel(
                        userName = userName,
                        telemetry = telemetry,
                        language = language,
                        voicePersonality = voicePersonality,
                        modifier = Modifier
                            .weight(0.95f)
                            .fillMaxHeight()
                    )

                    // CENTER STAGE: Glowing J.A.R.V.I.S Arc Orb + Live Status / Streaming Reply
                    Column(
                        modifier = Modifier
                            .weight(1.25f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        CenterJarvisOrbStage(
                            copy = copy,
                            isBn = isBn,
                            voiceState = voiceState,
                            isGeneratingChat = isGeneratingChat,
                            streamingReply = streamingReply,
                            orbSize = 210.dp,
                            onOrbClick = { triggerVoiceToggle() },
                            onStopSpeaking = onStopSpeaking
                        )
                    }

                    // RIGHT PANEL: Conversation Preview + Today's Events + Reminders + Missions
                    ConversationAndMissionPanel(
                        copy = copy,
                        isBn = isBn,
                        messages = messages,
                        plans = plans,
                        events = events,
                        reminders = reminders,
                        pendingApprovalsCount = pendingApprovalsCount,
                        onClearHistory = onClearHistory,
                        onExportChat = onExportChat,
                        onOpenAddEvent = { showAddEventDialog = true },
                        onDeleteEvent = onDeleteEvent,
                        onOpenAddReminder = { showAddReminderDialog = true },
                        onToggleReminder = onToggleReminder,
                        onDeleteReminder = onDeleteReminder,
                        onOpenChatsDrawer = onOpenChatsDrawer,
                        onSpeakText = onSpeakText,
                        onOpenPlanner = onOpenPlanner,
                        onOpenApprovals = onOpenApprovals,
                        modifier = Modifier
                            .weight(1.0f)
                            .fillMaxHeight()
                    )
                }
            } else {
                // COMPACT PHONE PORTRAIT HUD
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Center R . C Orb + Title + Status
                    CenterJarvisOrbStage(
                        copy = copy,
                        isBn = isBn,
                        voiceState = voiceState,
                        isGeneratingChat = isGeneratingChat,
                        streamingReply = streamingReply,
                        orbSize = 184.dp,
                        onOrbClick = { triggerVoiceToggle() },
                        onStopSpeaking = onStopSpeaking
                    )

                    // Latest Conversation Preview Card (or Quick Prompts when empty)
                    CompactConversationCard(
                        copy = copy,
                        isBn = isBn,
                        messages = messages,
                        onSendQuickPrompt = { prompt -> onSendMessage(prompt, InputSource.TEXT) },
                        onSpeakText = onSpeakText,
                        onCreatePlan = onCreatePlanFromText,
                        onOpenChatsDrawer = onOpenChatsDrawer,
                        onClearHistory = onClearHistory,
                        onExportChat = onExportChat
                    )

                    // TODAY'S EVENTS & REMINDERS Card (matching reference screenshot right panel)
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MidnightNavy,
                        border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            TodaysEventsSection(
                                isBn = isBn,
                                events = events,
                                onOpenAddDialog = { showAddEventDialog = true },
                                onDeleteEvent = onDeleteEvent
                            )
                            RemindersSection(
                                isBn = isBn,
                                reminders = reminders,
                                onOpenAddDialog = { showAddReminderDialog = true },
                                onToggleReminder = onToggleReminder,
                                onDeleteReminder = onDeleteReminder
                            )
                        }
                    }

                    // Quick Mission & Approval Status Strip
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        HudMetricTile(
                            icon = Icons.Default.AccountTree,
                            title = if (isBn) "সক্রিয় প্ল্যান" else "Active Plans",
                            value = plans.size.toString(),
                            accent = ElectricCyan,
                            onClick = onOpenPlanner,
                            modifier = Modifier.weight(1f)
                        )
                        HudMetricTile(
                            icon = Icons.Default.Shield,
                            title = if (isBn) "অনুমোদন" else "Approvals",
                            value = if (pendingApprovalsCount > 0) "$pendingApprovalsCount Pending" else if (isBn) "নিরাপদ" else "Secured",
                            accent = if (pendingApprovalsCount > 0) StatusAmber else StatusEmerald,
                            onClick = onOpenApprovals,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Collapsible Real System Stats & AI Configuration Card
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MidnightNavy,
                        border = BorderStroke(1.dp, BorderGlow.copy(alpha = 0.65f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { showCompactTelemetry = !showCompactTelemetry },
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(if (telemetry.networkOnline) StatusEmerald else StatusAmber)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = if (isBn) "সিস্টেম স্ট্যাটাস ও এআই কনফিগ" else "SYSTEM STATS & AI CONFIG",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = ElectricCyan
                                    )
                                }
                                Icon(
                                    imageVector = if (showCompactTelemetry) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                    contentDescription = "Toggle telemetry",
                                    tint = ElectricCyan
                                )
                            }

                            AnimatedVisibility(visible = showCompactTelemetry) {
                                Column(modifier = Modifier.padding(top = 12.dp)) {
                                    SystemStatsContent(
                                        userName = userName,
                                        telemetry = telemetry,
                                        language = language,
                                        voicePersonality = voicePersonality
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Signature Glowing Bottom Command Input Bar (exact Home_Page_3e9c581c.png design)
        GlowingCommandInputBar(
            value = inputText,
            onValueChange = { inputText = it },
            placeholder = if (isBn) "এখানে লিখুন..." else "type here ...",
            isListening = voiceState.listening,
            isGenerating = isGeneratingChat,
            onVoiceClick = { triggerVoiceToggle() },
            onChatsClick = onOpenChatsDrawer,
            onSettingsClick = onOpenControlCenter,
            onSendClick = {
                val clean = inputText.trim()
                if (clean.isNotEmpty() && !isGeneratingChat) {
                    inputText = ""
                    onSendMessage(clean, InputSource.TEXT)
                }
            }
        )
    }

    if (showAddEventDialog) {
        AddEventDialog(
            isBn = isBn,
            onAdd = { title, timeLabel -> onAddEvent(title, timeLabel) },
            onDismiss = { showAddEventDialog = false }
        )
    }

    if (showAddReminderDialog) {
        AddReminderDialog(
            isBn = isBn,
            onAdd = { title, timeLabel -> onAddReminder(title, timeLabel) },
            onDismiss = { showAddReminderDialog = false }
        )
    }
}

@Composable
private fun CenterJarvisOrbStage(
    copy: JarvisCopy,
    isBn: Boolean,
    voiceState: VoiceEngineState,
    isGeneratingChat: Boolean,
    streamingReply: String?,
    orbSize: androidx.compose.ui.unit.Dp,
    onOrbClick: () -> Unit,
    onStopSpeaking: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .clip(CircleShape)
            .clickable { onOrbClick() }
            .testTag("jarvis_center_orb")
    ) {
        JarvisPulseOrb(
            isListening = voiceState.listening,
            isThinking = isGeneratingChat,
            isSpeaking = voiceState.speaking,
            rmsLevel = voiceState.rmsLevel,
            size = orbSize
        )
    }

    Spacer(modifier = Modifier.height(10.dp))

    Text(
        text = "R . C",
        style = MaterialTheme.typography.headlineMedium.copy(
            fontWeight = FontWeight.Bold,
            letterSpacing = 8.sp
        ),
        color = ElectricCyan,
        textAlign = TextAlign.Center
    )

    Spacer(modifier = Modifier.height(6.dp))

    Text(
        text = when {
            voiceState.listening && voiceState.partialTranscript.isNotBlank() ->
                "\"${voiceState.partialTranscript}\""
            voiceState.listening -> copy.voiceListeningHint
            isGeneratingChat -> copy.statusThinking
            voiceState.speaking -> copy.statusSpeaking
            else -> if (isBn) "ভয়েস বা টেক্সট নির্দেশের জন্য প্রস্তুত..." else "Tap orb for voice or type below..."
        },
        style = MaterialTheme.typography.bodySmall,
        color = TextSecondary,
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(horizontal = 16.dp)
    )

    if (voiceState.speaking) {
        Spacer(modifier = Modifier.height(8.dp))
        Surface(
            onClick = onStopSpeaking,
            shape = RoundedCornerShape(999.dp),
            color = StatusCrimson.copy(alpha = 0.16f),
            border = BorderStroke(1.dp, StatusCrimson),
            modifier = Modifier.testTag("stop_tts_button")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Stop,
                    contentDescription = copy.stopSpeaking,
                    tint = StatusCrimson,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(copy.stopSpeaking, style = MaterialTheme.typography.labelSmall, color = StatusCrimson)
            }
        }
    }

    if (streamingReply != null) {
        Spacer(modifier = Modifier.height(12.dp))
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color(0xFF060E1A),
            border = BorderStroke(1.2.dp, NeonCyanGlow.copy(alpha = 0.8f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        color = ElectricCyan,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (streamingReply.isBlank()) copy.statusThinking else "RC • STREAMING",
                        style = MaterialTheme.typography.labelSmall,
                        color = ElectricCyan
                    )
                }
                if (streamingReply.isNotBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = streamingReply,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary
                    )
                }
            }
        }
    }
}

@Composable
private fun SystemStatsPanel(
    userName: String,
    telemetry: DeviceTelemetry,
    language: AppLanguage,
    voicePersonality: VoicePersonality,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MidnightNavy.copy(alpha = 0.92f),
        border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.45f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            SystemStatsContent(
                userName = userName,
                telemetry = telemetry,
                language = language,
                voicePersonality = voicePersonality
            )
        }
    }
}

@Composable
private fun SystemStatsContent(
    userName: String,
    telemetry: DeviceTelemetry,
    language: AppLanguage,
    voicePersonality: VoicePersonality
) {
    val isBn = language == AppLanguage.BENGALI
    Text(
        text = "${if (isBn) telemetry.greetingBn else telemetry.greetingEn}, ${userName.substringBefore(" ")}",
        style = MaterialTheme.typography.titleLarge,
        color = ElectricCyan
    )
    Spacer(modifier = Modifier.height(3.dp))
    Text(
        text = if (isBn) "স্বাগতম! আজ আপনাকে কীভাবে সাহায্য করতে পারি?" else "Welcome! How can I help you today?",
        style = MaterialTheme.typography.bodySmall,
        color = TextPrimary
    )

    Spacer(modifier = Modifier.height(14.dp))
    HorizontalDivider(color = SubtleDivider)
    Spacer(modifier = Modifier.height(14.dp))

    Text(
        text = "SYSTEM STATS",
        style = MaterialTheme.typography.labelMedium,
        color = ElectricCyan
    )
    Spacer(modifier = Modifier.height(10.dp))

    TelemetryProgressRow(
        label = "CPU Usage",
        progress = telemetry.cpuUsagePercent / 100f,
        valueText = "${telemetry.cpuUsagePercent}%",
        barColor = StatusCoral
    )
    if (telemetry.deviceTempCelsius != null) {
        Spacer(modifier = Modifier.height(8.dp))
        TelemetryProgressRow(
            label = "Device Temp",
            progress = (telemetry.deviceTempCelsius / 90f).coerceIn(0f, 1f),
            valueText = "${telemetry.deviceTempCelsius}°C",
            barColor = StatusCrimson
        )
    }
    Spacer(modifier = Modifier.height(8.dp))

    TelemetryProgressRow(
        label = "RAM Usage",
        progress = telemetry.ramFraction,
        valueText = String.format(Locale.US, "%.1f GB", telemetry.ramUsedGb),
        barColor = StatusEmerald
    )
    Spacer(modifier = Modifier.height(8.dp))

    TelemetryProgressRow(
        label = "Storage",
        progress = telemetry.storageFraction,
        valueText = String.format(Locale.US, "%.0f/%.0f GB", telemetry.storageUsedGb, telemetry.storageTotalGb),
        barColor = StatusViolet
    )
    if (telemetry.batteryPercent >= 0) {
        Spacer(modifier = Modifier.height(8.dp))
        TelemetryProgressRow(
            label = "Battery",
            progress = telemetry.batteryPercent / 100f,
            valueText = "${telemetry.batteryPercent}%",
            barColor = if (telemetry.batteryPercent < 25) StatusCoral else ElectricCyan
        )
    }

    Spacer(modifier = Modifier.height(12.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(if (telemetry.networkOnline) StatusEmerald else StatusAmber)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = if (telemetry.networkOnline) "NET ONLINE" else "NET OFFLINE",
            style = MaterialTheme.typography.labelSmall,
            color = if (telemetry.networkOnline) StatusEmerald else StatusAmber
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = telemetry.networkSpeedLabel,
            style = MaterialTheme.typography.labelSmall,
            color = ElectricCyan
        )
    }

    Spacer(modifier = Modifier.height(16.dp))

    // AI CONFIGURATION Sub-Card
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = DeepAbyss.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "AI CONFIGURATION",
                style = MaterialTheme.typography.labelMedium,
                color = ElectricCyan,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            HorizontalDivider(color = SubtleDivider)
            ConfigKeyValueRow("AI Engine", "GEMINI")
            HorizontalDivider(color = SubtleDivider.copy(alpha = 0.5f))
            ConfigKeyValueRow("Language", if (isBn) "বাংলা" else "English")
            HorizontalDivider(color = SubtleDivider.copy(alpha = 0.5f))
            ConfigKeyValueRow("Voice", if (isBn) voicePersonality.labelBn else voicePersonality.labelEn)
        }
    }
}

@Composable
private fun TelemetryProgressRow(
    label: String,
    progress: Float,
    valueText: String,
    barColor: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = TextPrimary,
            modifier = Modifier.width(74.dp)
        )
        LinearProgressIndicator(
            progress = { progress.coerceIn(0f, 1f) },
            color = barColor,
            trackColor = SlateBlueSurface,
            modifier = Modifier
                .weight(1f)
                .height(6.dp)
                .clip(RoundedCornerShape(999.dp))
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = valueText,
            style = MaterialTheme.typography.labelSmall,
            color = ElectricCyan
        )
    }
}

@Composable
private fun ConfigKeyValueRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        Text(text = value, style = MaterialTheme.typography.labelMedium, color = ElectricCyan)
    }
}

@Composable
private fun ConversationAndMissionPanel(
    copy: JarvisCopy,
    isBn: Boolean,
    messages: List<ChatMessage>,
    plans: List<TaskPlan>,
    events: List<CalendarEvent>,
    reminders: List<ReminderItem>,
    pendingApprovalsCount: Int,
    onClearHistory: () -> Unit,
    onExportChat: () -> Unit,
    onOpenAddEvent: () -> Unit,
    onDeleteEvent: (CalendarEvent) -> Unit,
    onOpenAddReminder: () -> Unit,
    onToggleReminder: (ReminderItem) -> Unit,
    onDeleteReminder: (ReminderItem) -> Unit,
    onOpenChatsDrawer: () -> Unit,
    onSpeakText: (String) -> Unit,
    onOpenPlanner: () -> Unit,
    onOpenApprovals: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MidnightNavy.copy(alpha = 0.92f),
        border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.45f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (isBn) "কথোপকথন" else "CONVERSATION",
                    style = MaterialTheme.typography.labelMedium,
                    color = ElectricCyan
                )
                Surface(
                    onClick = onOpenChatsDrawer,
                    shape = RoundedCornerShape(8.dp),
                    color = SlateBlueSurface,
                    border = BorderStroke(0.75.dp, ElectricCyan.copy(alpha = 0.5f)),
                    modifier = Modifier.testTag("wide_open_chats_button")
                ) {
                    Text(
                        text = if (isBn) "সব চ্যাট" else "All Chats",
                        style = MaterialTheme.typography.labelSmall,
                        color = ElectricCyan,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    onClick = onClearHistory,
                    shape = RoundedCornerShape(10.dp),
                    color = SlateBlueSurface,
                    border = BorderStroke(1.dp, BorderGlow),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("wide_clear_chat_button")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = copy.clearChat,
                            tint = TextPrimary,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(if (isBn) "মুছুন" else "Clear", style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                    }
                }
                Surface(
                    onClick = onExportChat,
                    shape = RoundedCornerShape(10.dp),
                    color = SlateBlueSurface,
                    border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("wide_export_chat_button")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Download,
                            contentDescription = "Export Chat",
                            tint = ElectricCyan,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(if (isBn) "এক্সপোর্ট" else "Export Chat", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                    }
                }
            }

            // Recent conversation snippet card
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = DeepAbyss.copy(alpha = 0.72f),
                border = BorderStroke(1.dp, SubtleDivider),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (messages.isEmpty()) {
                        Text(
                            text = copy.emptyChatBody,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    } else {
                        messages.takeLast(3).forEach { msg ->
                            val isUser = MessageRole.safeValueOf(msg.role) == MessageRole.USER
                            Column {
                                Text(
                                    text = msg.content,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextPrimary,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = if (isUser) "USER" else "RC",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ElectricCyan
                                    )
                                    if (!isUser) {
                                        IconButton(
                                            onClick = { onSpeakText(msg.content) },
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                                contentDescription = copy.speakResponse,
                                                tint = ElectricCyan,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // TODAY'S EVENTS (exact Home_Page_3e9c581c.png module)
            TodaysEventsSection(
                isBn = isBn,
                events = events,
                onOpenAddDialog = onOpenAddEvent,
                onDeleteEvent = onDeleteEvent
            )

            // REMINDERS (exact Home_Page_3e9c581c.png module)
            RemindersSection(
                isBn = isBn,
                reminders = reminders,
                onOpenAddDialog = onOpenAddReminder,
                onToggleReminder = onToggleReminder,
                onDeleteReminder = onDeleteReminder
            )

            // Quick Planner & Safety Approvals strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    onClick = onOpenPlanner,
                    shape = RoundedCornerShape(12.dp),
                    color = DeepAbyss.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, SubtleDivider),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = if (isBn) "প্ল্যান" else "PLANS",
                            style = MaterialTheme.typography.labelSmall,
                            color = ElectricCyan
                        )
                        Text(
                            text = "${plans.size} active",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextPrimary
                        )
                    }
                }
                Surface(
                    onClick = onOpenApprovals,
                    shape = RoundedCornerShape(12.dp),
                    color = DeepAbyss.copy(alpha = 0.72f),
                    border = BorderStroke(
                        1.dp,
                        if (pendingApprovalsCount > 0) StatusAmber.copy(alpha = 0.6f) else SubtleDivider
                    ),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = if (isBn) "অনুমোদন" else "GUARD",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (pendingApprovalsCount > 0) StatusAmber else StatusEmerald
                        )
                        Text(
                            text = if (pendingApprovalsCount > 0) "$pendingApprovalsCount pending" else "Armed",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (pendingApprovalsCount > 0) StatusAmber else TextPrimary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactConversationCard(
    copy: JarvisCopy,
    isBn: Boolean,
    messages: List<ChatMessage>,
    onSendQuickPrompt: (String) -> Unit,
    onSpeakText: (String) -> Unit,
    onCreatePlan: (String) -> Unit,
    onOpenChatsDrawer: () -> Unit,
    onClearHistory: () -> Unit,
    onExportChat: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MidnightNavy,
        border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (isBn) "সর্বশেষ কথোপকথন" else "CONVERSATION",
                    style = MaterialTheme.typography.labelMedium,
                    color = ElectricCyan
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (messages.isNotEmpty()) {
                        Surface(
                            onClick = onClearHistory,
                            shape = RoundedCornerShape(8.dp),
                            color = SlateBlueSurface,
                            border = BorderStroke(0.5.dp, BorderGlow),
                            modifier = Modifier.testTag("compact_clear_chat")
                        ) {
                            Text(
                                text = if (isBn) "মুছুন" else "Clear",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        Surface(
                            onClick = onExportChat,
                            shape = RoundedCornerShape(8.dp),
                            color = SlateBlueSurface,
                            border = BorderStroke(0.5.dp, ElectricCyan.copy(alpha = 0.55f)),
                            modifier = Modifier.testTag("compact_export_chat")
                        ) {
                            Text(
                                text = if (isBn) "এক্সপোর্ট" else "Export",
                                style = MaterialTheme.typography.labelSmall,
                                color = ElectricCyan,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Surface(
                        onClick = onOpenChatsDrawer,
                        shape = RoundedCornerShape(8.dp),
                        color = SlateBlueSurface,
                        border = BorderStroke(0.5.dp, ElectricCyan.copy(alpha = 0.65f)),
                        modifier = Modifier.testTag("compact_open_chats")
                    ) {
                        Text(
                            text = if (isBn) "চ্যাট (${messages.size})" else "Chats (${messages.size})",
                            style = MaterialTheme.typography.labelSmall,
                            color = ElectricCyan,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (messages.isEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    copy.quickPrompts.take(3).forEachIndexed { idx, prompt ->
                        Surface(
                            onClick = { onSendQuickPrompt(prompt) },
                            shape = RoundedCornerShape(12.dp),
                            color = DeepAbyss.copy(alpha = 0.8f),
                            border = BorderStroke(0.8.dp, BorderGlow),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("quick_prompt_$idx")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = null,
                                    tint = ElectricCyan,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = prompt,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextPrimary
                                )
                            }
                        }
                    }
                }
            } else {
                val recent = messages.takeLast(2)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    recent.forEach { msg ->
                        val isUser = MessageRole.safeValueOf(msg.role) == MessageRole.USER
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isUser) CobaltContainer else DeepAbyss.copy(alpha = 0.85f),
                            border = BorderStroke(
                                1.dp,
                                if (isUser) CobaltPulse.copy(alpha = 0.6f) else ElectricCyan.copy(alpha = 0.65f)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(11.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (isUser) "YOU" else "RC",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isUser) ElectricCyan else StatusEmerald
                                    )
                                    if (!isUser) {
                                        Surface(
                                            onClick = { onSpeakText(msg.content) },
                                            shape = RoundedCornerShape(8.dp),
                                            color = SlateBlueSurface
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                                    contentDescription = copy.speakResponse,
                                                    tint = ElectricCyan,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(copy.speakResponse, style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                                            }
                                        }
                                    } else {
                                        Surface(
                                            onClick = { onCreatePlan(msg.content) },
                                            shape = RoundedCornerShape(8.dp),
                                            color = DeepAbyss.copy(alpha = 0.6f)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.AccountTree,
                                                    contentDescription = copy.makePlanAction,
                                                    tint = ElectricCyan,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(copy.makePlanAction, style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                                            }
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = msg.content,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextPrimary,
                                    maxLines = 4,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HudMetricTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    value: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = MidnightNavy,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = accent,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(text = title, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                Text(text = value, style = MaterialTheme.typography.titleSmall, color = accent)
            }
        }
    }
}

/**
 * Glowing bottom command input bar matching Home_Page_3e9c581c.png:
 * "type here ..." + [Mic] [Chats] [Settings] [Send/Play]
 */
@Composable
private fun GlowingCommandInputBar(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    isListening: Boolean,
    isGenerating: Boolean,
    onVoiceClick: () -> Unit,
    onChatsClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onSendClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(DeepAbyss)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color(0xFF0A101B),
            border = BorderStroke(
                width = 1.2.dp,
                color = if (isListening) StatusCrimson else ElectricCyan.copy(alpha = 0.65f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 620.dp)
                .drawBehind {
                    drawRoundRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                ElectricCyan.copy(alpha = 0.18f),
                                CobaltPulse.copy(alpha = 0.22f),
                                ElectricCyan.copy(alpha = 0.18f)
                            )
                        ),
                        cornerRadius = CornerRadius(20.dp.toPx(), 20.dp.toPx())
                    )
                }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (value.isEmpty()) {
                        Text(
                            text = placeholder,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextMuted
                        )
                    }
                    BasicTextField(
                        value = value,
                        onValueChange = onValueChange,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = TextPrimary),
                        cursorBrush = SolidColor(ElectricCyan),
                        maxLines = 3,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("chat_message_input")
                    )
                }

                // 1. Microphone Voice Input
                IconButton(
                    onClick = onVoiceClick,
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("voice_input_button")
                ) {
                    Icon(
                        imageVector = if (isListening) Icons.Default.Stop else Icons.Default.Mic,
                        contentDescription = "Voice input",
                        tint = if (isListening) StatusCrimson else TextPrimary,
                        modifier = Modifier.size(21.dp)
                    )
                }

                // 2. Chats Slide-Over Drawer
                IconButton(
                    onClick = onChatsClick,
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("open_chats_drawer_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.ChatBubbleOutline,
                        contentDescription = "Open chat history",
                        tint = TextPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                // 3. Control Center Settings Modal
                IconButton(
                    onClick = onSettingsClick,
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("open_control_center_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = "Open Control Center",
                        tint = TextPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                // 4. Send / Execute Command
                IconButton(
                    onClick = onSendClick,
                    enabled = value.isNotBlank() && !isGenerating,
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("send_message_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayCircleOutline,
                        contentDescription = "Send command",
                        tint = if (value.isNotBlank() && !isGenerating) ElectricCyan else TextMuted,
                        modifier = Modifier.size(23.dp)
                    )
                }
            }
        }
    }
}
