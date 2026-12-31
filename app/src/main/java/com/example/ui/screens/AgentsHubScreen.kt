package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.example.core.AppLanguage
import com.example.core.JarvisCopy
import com.example.data.model.CodePlatform
import com.example.data.model.CodeProject
import com.example.data.model.ExecutionLog
import com.example.data.model.LogLevel
import com.example.data.model.PlanStatus
import com.example.data.model.ResearchReport
import com.example.data.model.TaskPlan
import com.example.data.model.VideoProject
import com.example.data.model.VideoProjectStatus
import com.example.domain.agent.AgentOperationalState
import com.example.domain.agent.SpecializedAgentProfile
import com.example.domain.agent.SpecializedAgentsCatalog
import com.example.ui.StreamUiState
import com.example.ui.components.HudEmptyState
import com.example.ui.components.StatusPill
import com.example.ui.theme.CobaltPulse
import com.example.ui.theme.DeepAbyss
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.MidnightNavy
import com.example.ui.theme.SlateBlueSurface
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusCrimson
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.StatusViolet
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

enum class AgentsSubTab(val labelEn: String, val labelBn: String) {
    DIRECTORY("15 Agents", "১৫ এজেন্ট"),
    MISSIONS("Missions", "মিশন ও প্ল্যান"),
    LOGS("Live Logs", "লাইভ লগ"),
    CODING("Coding Lab", "কোডিং ল্যাব"),
    HISTORY("History", "ইতিহাস")
}

@Composable
fun AgentsHubScreen(
    copy: JarvisCopy,
    language: AppLanguage,
    activeSubTab: AgentsSubTab,
    onSelectSubTab: (AgentsSubTab) -> Unit,
    plansState: StreamUiState<List<TaskPlan>>,
    executionLogsState: StreamUiState<List<ExecutionLog>>,
    codeProjectsState: StreamUiState<List<CodeProject>>,
    videoProjectsState: StreamUiState<List<VideoProject>>,
    researchReportsState: StreamUiState<List<ResearchReport>>,
    isGeneratingPlan: Boolean,
    executingPlanId: String?,
    isGeneratingCode: Boolean,
    debuggingProjectId: String?,
    onGeneratePlan: (String) -> Unit,
    onRunPlan: (TaskPlan) -> Unit,
    onCancelPlan: (TaskPlan) -> Unit,
    onDeletePlan: (TaskPlan) -> Unit,
    onClearLogs: () -> Unit,
    onGenerateCode: (CodePlatform, String) -> Unit,
    onDebugCode: (CodeProject, String) -> Unit,
    onExportCode: (CodeProject) -> Unit,
    onDeleteCode: (CodeProject) -> Unit,
    onOpenStudio: () -> Unit,
    onOpenResearch: () -> Unit,
    onOpenApprovals: () -> Unit
) {
    BackHandler(enabled = activeSubTab != AgentsSubTab.DIRECTORY) {
        onSelectSubTab(AgentsSubTab.DIRECTORY)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DeepAbyss)
    ) {
        // Sub-tab switcher strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MidnightNavy)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AgentsSubTab.entries.forEach { tab ->
                val selected = activeSubTab == tab
                FilterChip(
                    selected = selected,
                    onClick = { onSelectSubTab(tab) },
                    label = {
                        Text(if (language == AppLanguage.BENGALI) tab.labelBn else tab.labelEn)
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ElectricCyan,
                        selectedLabelColor = DeepAbyss,
                        containerColor = SlateBlueSurface,
                        labelColor = TextSecondary
                    ),
                    modifier = Modifier.testTag("agents_subtab_${tab.name.lowercase()}")
                )
            }
        }

        Box(modifier = Modifier.weight(1f)) {
            when (activeSubTab) {
                AgentsSubTab.DIRECTORY -> {
                    SpecializedAgentsDirectory(
                        language = language,
                        onDispatchAgent = { agent ->
                            when (agent.id) {
                                "research_agent", "web_browsing_agent" -> onOpenResearch()
                                "coding_agent" -> onSelectSubTab(AgentsSubTab.CODING)
                                "video_generation_agent", "video_editing_agent", "image_generation_agent",
                                "script_writing_agent", "voiceover_agent" -> onOpenStudio()
                                else -> {
                                    val prompt = if (language == AppLanguage.BENGALI) {
                                        agent.quickMissionPromptBn
                                    } else {
                                        agent.quickMissionPromptEn
                                    }
                                    onGeneratePlan(prompt)
                                    onSelectSubTab(AgentsSubTab.MISSIONS)
                                }
                            }
                        }
                    )
                }

                AgentsSubTab.MISSIONS -> {
                    PlannerScreen(
                        copy = copy,
                        plansState = plansState,
                        isGeneratingPlan = isGeneratingPlan,
                        executingPlanId = executingPlanId,
                        onGeneratePlan = onGeneratePlan,
                        onRunPlan = onRunPlan,
                        onCancelPlan = onCancelPlan,
                        onDeletePlan = onDeletePlan,
                        onOpenApprovals = onOpenApprovals
                    )
                }

                AgentsSubTab.LOGS -> {
                    ExecutionLogsConsole(
                        language = language,
                        logsState = executionLogsState,
                        onClearLogs = onClearLogs
                    )
                }

                AgentsSubTab.CODING -> {
                    CodingLabPanel(
                        language = language,
                        codeProjectsState = codeProjectsState,
                        isGeneratingCode = isGeneratingCode,
                        debuggingProjectId = debuggingProjectId,
                        onGenerateCode = onGenerateCode,
                        onDebugProject = onDebugCode,
                        onExportProject = onExportCode,
                        onDeleteProject = onDeleteCode
                    )
                }

                AgentsSubTab.HISTORY -> {
                    CompletedWorkHistoryPanel(
                        language = language,
                        plansState = plansState,
                        videoProjectsState = videoProjectsState,
                        researchReportsState = researchReportsState,
                        codeProjectsState = codeProjectsState
                    )
                }
            }
        }
    }
}

@Composable
private fun SpecializedAgentsDirectory(
    language: AppLanguage,
    onDispatchAgent: (SpecializedAgentProfile) -> Unit
) {
    val domains = listOf("ALL", "INTELLIGENCE", "STUDIO", "ENGINEERING", "AUTOMATION", "DISTRIBUTION", "CORE", "VERIFICATION")
    var selectedDomain by rememberSaveable { mutableStateOf("ALL") }

    val filteredAgents = remember(selectedDomain) {
        if (selectedDomain == "ALL") SpecializedAgentsCatalog.allAgents
        else SpecializedAgentsCatalog.allAgents.filter { it.domain == selectedDomain }
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item(key = "agents_header") {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Hub, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(22.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (language == AppLanguage.BENGALI) "RC মাল্টি-এজেন্ট সিস্টেম (১৫)" else "RC MULTI-AGENT ORCHESTRA (15)",
                        style = MaterialTheme.typography.titleMedium,
                        color = ElectricCyan
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (language == AppLanguage.BENGALI) {
                        "প্রতিটি বিশেষায়িত এজেন্টের নির্ধারিত টুল, অনুমতি ও দায়িত্ব রয়েছে।"
                    } else {
                        "Each specialized agent has defined tools, permission boundaries, and operational status."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    domains.forEach { domain ->
                        FilterChip(
                            selected = selectedDomain == domain,
                            onClick = { selectedDomain = domain },
                            label = { Text(domain, style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CobaltPulse,
                                selectedLabelColor = TextPrimary,
                                containerColor = SlateBlueSurface,
                                labelColor = TextSecondary
                            )
                        )
                    }
                }
            }
        }

        items(filteredAgents, key = { it.id }) { agent ->
            val stateColor = when (agent.operationalState) {
                AgentOperationalState.OPERATIONAL -> StatusEmerald
                AgentOperationalState.HYBRID_GATED -> StatusAmber
                AgentOperationalState.APPROVAL_GATED -> StatusCrimson
            }
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MidnightNavy,
                border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.35f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("agent_card_${agent.id}")
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusPill(text = "#${agent.number.toString().padStart(2, '0')} ${agent.domain}", color = ElectricCyan)
                        Spacer(modifier = Modifier.width(6.dp))
                        StatusPill(
                            text = if (language == AppLanguage.BENGALI) agent.operationalState.labelBn else agent.operationalState.labelEn,
                            color = stateColor
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = if (language == AppLanguage.BENGALI) agent.nameBn else agent.nameEn,
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (language == AppLanguage.BENGALI) agent.responsibilityBn else agent.responsibilityEn,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Tools: ${agent.assignedTools.joinToString(" • ")}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                        color = ElectricCyan
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Permissions: ${agent.permissionRequirements}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = { onDispatchAgent(agent) },
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = DeepAbyss),
                        modifier = Modifier
                            .height(40.dp)
                            .testTag("dispatch_agent_${agent.id}")
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = when (agent.id) {
                                "research_agent", "web_browsing_agent" -> "Open Research Engine"
                                "coding_agent" -> "Open Coding Lab"
                                "video_generation_agent", "video_editing_agent", "image_generation_agent",
                                "script_writing_agent", "voiceover_agent" -> "Open Video Studio"
                                else -> if (language == AppLanguage.BENGALI) "মিশন চালু করুন" else "Dispatch Mission"
                            },
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ExecutionLogsConsole(
    language: AppLanguage,
    logsState: StreamUiState<List<ExecutionLog>>,
    onClearLogs: () -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item(key = "logs_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Terminal, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (language == AppLanguage.BENGALI) "লাইভ এজেন্ট এক্সিকিউশন লগ" else "LIVE AGENT EXECUTION LOGS",
                    style = MaterialTheme.typography.titleSmall,
                    color = ElectricCyan,
                    modifier = Modifier.weight(1f)
                )
                OutlinedButton(
                    onClick = onClearLogs,
                    border = BorderStroke(1.dp, StatusCrimson.copy(alpha = 0.5f)),
                    modifier = Modifier.testTag("clear_logs_button")
                ) {
                    Icon(Icons.Default.DeleteSweep, contentDescription = null, tint = StatusCrimson, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Clear", color = StatusCrimson, style = MaterialTheme.typography.labelSmall)
                }
            }
        }

        when (logsState) {
            is StreamUiState.Loading -> {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = ElectricCyan)
                    }
                }
            }

            is StreamUiState.Error -> {
                item {
                    HudEmptyState(icon = Icons.Default.Terminal, title = "Log Stream Error", body = logsState.message)
                }
            }

            is StreamUiState.Success -> {
                if (logsState.data.isEmpty()) {
                    item {
                        HudEmptyState(
                            icon = Icons.Default.Terminal,
                            title = if (language == AppLanguage.BENGALI) "কোনো লগ নেই" else "No Execution Logs Yet",
                            body = if (language == AppLanguage.BENGALI) {
                                "মিশন, রিসার্চ, কোডিং বা ভিডিও স্টুডিও চালালে প্রতিটি এজেন্টের ধাপ এখানে লাইভ দেখা যাবে।"
                            } else {
                                "Run a mission, research query, code build, or video pipeline to observe live multi-agent execution telemetry."
                            }
                        )
                    }
                } else {
                    items(logsState.data, key = { it.id }) { log ->
                        val lvl = LogLevel.safeValueOf(log.level)
                        val color = when (lvl) {
                            LogLevel.SUCCESS -> StatusEmerald
                            LogLevel.RETRY, LogLevel.WARNING -> StatusAmber
                            LogLevel.APPROVAL -> StatusViolet
                            LogLevel.ERROR -> StatusCrimson
                            LogLevel.INFO -> ElectricCyan
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MidnightNavy,
                            border = BorderStroke(1.dp, color.copy(alpha = 0.38f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    StatusPill(text = lvl.name, color = color)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = log.agentName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ElectricCyan
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                if (log.toolName.isNotBlank()) {
                                    Text(
                                        text = "tool: ${log.toolName}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                        color = TextMuted
                                    )
                                }
                                Text(
                                    text = log.message,
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                    color = TextPrimary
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
private fun CompletedWorkHistoryPanel(
    language: AppLanguage,
    plansState: StreamUiState<List<TaskPlan>>,
    videoProjectsState: StreamUiState<List<VideoProject>>,
    researchReportsState: StreamUiState<List<ResearchReport>>,
    codeProjectsState: StreamUiState<List<CodeProject>>
) {
    val completedPlans = (plansState as? StreamUiState.Success)?.data.orEmpty().filter {
        val s = PlanStatus.safeValueOf(it.status)
        s == PlanStatus.COMPLETED || s == PlanStatus.PARTIAL_UNAVAILABLE || s == PlanStatus.FAILED
    }
    val completedVideos = (videoProjectsState as? StreamUiState.Success)?.data.orEmpty().filter {
        VideoProjectStatus.safeValueOf(it.status) == VideoProjectStatus.COMPLETED
    }
    val reports = (researchReportsState as? StreamUiState.Success)?.data.orEmpty()
    val codeProjects = (codeProjectsState as? StreamUiState.Success)?.data.orEmpty()

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item(key = "history_summary") {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MidnightNavy,
                border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.History, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (language == AppLanguage.BENGALI) "সম্পন্ন কাজের আর্কাইভ" else "COMPLETED WORK & DELIVERABLES",
                            style = MaterialTheme.typography.titleSmall,
                            color = ElectricCyan
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        StatusPill(text = "${completedPlans.size} PLANS", color = StatusEmerald)
                        StatusPill(text = "${completedVideos.size} VIDEOS", color = ElectricCyan)
                        StatusPill(text = "${reports.size} REPORTS", color = CobaltPulse)
                        StatusPill(text = "${codeProjects.size} CODE", color = StatusViolet)
                    }
                }
            }
        }

        if (completedPlans.isEmpty() && completedVideos.isEmpty() && reports.isEmpty() && codeProjects.isEmpty()) {
            item {
                HudEmptyState(
                    icon = Icons.Default.CheckCircle,
                    title = if (language == AppLanguage.BENGALI) "কোনো সম্পন্ন কাজ নেই" else "No Completed Deliverables Yet",
                    body = if (language == AppLanguage.BENGALI) {
                        "সম্পন্ন মিশন, ভিডিও, রিসার্চ রিপোর্ট ও কোড প্রোজেক্ট এখানে সংরক্ষিত থাকবে।"
                    } else {
                        "Completed task plans, rendered videos, research reports, and code workspaces will appear here."
                    }
                )
            }
        }

        items(completedVideos, key = { "hist_vid_${it.id}" }) { vid ->
            HistoryEntryCard(
                badge = "VIDEO MP4",
                badgeColor = ElectricCyan,
                title = vid.title.ifBlank { vid.topic },
                subtitle = "${vid.format} • ${vid.aspectRatio} • Stage ${vid.stageIndex}/14"
            )
        }

        items(completedPlans, key = { "hist_plan_${it.id}" }) { plan ->
            HistoryEntryCard(
                badge = plan.status,
                badgeColor = if (plan.status == PlanStatus.COMPLETED.name) StatusEmerald else StatusAmber,
                title = plan.goal,
                subtitle = plan.outcomeSummary.ifBlank { plan.summary }
            )
        }

        items(reports, key = { "hist_res_${it.id}" }) { rep ->
            HistoryEntryCard(
                badge = "RESEARCH",
                badgeColor = CobaltPulse,
                title = rep.query,
                subtitle = "${rep.parsedSources().size} verified sources • ${rep.summary.take(140)}"
            )
        }

        items(codeProjects, key = { "hist_code_${it.id}" }) { proj ->
            HistoryEntryCard(
                badge = proj.platform,
                badgeColor = StatusViolet,
                title = proj.name,
                subtitle = "${proj.parsedFiles().size} files • ${proj.summary.take(140)}"
            )
        }
    }
}

@Composable
private fun HistoryEntryCard(
    badge: String,
    badgeColor: androidx.compose.ui.graphics.Color,
    title: String,
    subtitle: String
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MidnightNavy,
        border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            StatusPill(text = badge, color = badgeColor)
            Spacer(modifier = Modifier.height(6.dp))
            Text(text = title, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
            Spacer(modifier = Modifier.height(2.dp))
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }
    }
}
