package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.core.AppLanguage
import com.example.core.JarvisCopy
import com.example.data.model.ApprovalRequest
import com.example.data.model.CustomToolSpec
import com.example.data.model.MemoryCategory
import com.example.data.model.PersonalMemory
import com.example.domain.agent.ModularToolRegistry
import com.example.domain.agent.ModularToolSpec
import com.example.domain.agent.ToolOperationalStatus
import com.example.ui.StreamUiState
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

enum class VaultSubTab(val labelEn: String, val labelBn: String) {
    MEMORY("Personal Memory", "ব্যক্তিগত মেমরি"),
    TOOLS("Tool Registry", "টুল রেজিস্ট্রি"),
    APPROVALS("Approvals & Safety", "অনুমোদন ও নিরাপত্তা")
}

@Composable
fun VaultHubScreen(
    copy: JarvisCopy,
    language: AppLanguage,
    activeSubTab: VaultSubTab,
    onSelectSubTab: (VaultSubTab) -> Unit,
    pendingApprovalsCount: Int,
    memoriesState: StreamUiState<List<PersonalMemory>>,
    approvalsState: StreamUiState<List<ApprovalRequest>>,
    customToolsState: StreamUiState<List<CustomToolSpec>>,
    processingApprovalId: String?,
    testingToolId: String?,
    onAddMemory: (String, String, MemoryCategory, Boolean) -> Unit,
    onUpdateMemory: (String, String, String, MemoryCategory, Boolean) -> Unit,
    onTogglePinMemory: (PersonalMemory) -> Unit,
    onDeleteMemory: (PersonalMemory) -> Unit,
    onDecideApproval: (ApprovalRequest, Boolean, String) -> Unit,
    onRegisterCustomTool: (
        name: String,
        displayName: String,
        description: String,
        endpointUrl: String,
        httpMethod: String,
        inputSchemaJson: String,
        outputSchemaJson: String,
        permissionNote: String,
        requiresApproval: Boolean
    ) -> Unit,
    onToggleCustomTool: (CustomToolSpec) -> Unit,
    onDeleteCustomTool: (CustomToolSpec) -> Unit,
    onTestCustomTool: (CustomToolSpec, String) -> Unit
) {
    BackHandler(enabled = activeSubTab != VaultSubTab.MEMORY) {
        onSelectSubTab(VaultSubTab.MEMORY)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DeepAbyss)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MidnightNavy)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            VaultSubTab.entries.forEach { tab ->
                val baseLabel = if (language == AppLanguage.BENGALI) tab.labelBn else tab.labelEn
                val label = if (tab == VaultSubTab.APPROVALS && pendingApprovalsCount > 0) {
                    "$baseLabel ($pendingApprovalsCount)"
                } else baseLabel
                FilterChip(
                    selected = activeSubTab == tab,
                    onClick = { onSelectSubTab(tab) },
                    label = { Text(label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ElectricCyan,
                        selectedLabelColor = DeepAbyss,
                        containerColor = SlateBlueSurface,
                        labelColor = TextSecondary
                    ),
                    modifier = Modifier.testTag("vault_subtab_${tab.name.lowercase()}")
                )
            }
        }

        Box(modifier = Modifier.weight(1f)) {
            when (activeSubTab) {
                VaultSubTab.MEMORY -> {
                    MemoryScreen(
                        copy = copy,
                        language = language,
                        memoriesState = memoriesState,
                        onAddMemory = onAddMemory,
                        onUpdateMemory = onUpdateMemory,
                        onTogglePin = onTogglePinMemory,
                        onDeleteMemory = onDeleteMemory
                    )
                }

                VaultSubTab.TOOLS -> {
                    ToolRegistryPanel(
                        language = language,
                        customToolsState = customToolsState,
                        testingToolId = testingToolId,
                        onRegisterCustomTool = onRegisterCustomTool,
                        onToggleCustomTool = onToggleCustomTool,
                        onDeleteCustomTool = onDeleteCustomTool,
                        onTestCustomTool = onTestCustomTool
                    )
                }

                VaultSubTab.APPROVALS -> {
                    Column(modifier = Modifier.fillMaxSize()) {
                        AndroidSecurityStatusStrip(language = language)
                        Box(modifier = Modifier.weight(1f)) {
                            ApprovalsScreen(
                                copy = copy,
                                language = language,
                                approvalsState = approvalsState,
                                processingApprovalId = processingApprovalId,
                                onDecideApproval = onDecideApproval
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AndroidSecurityStatusStrip(language: AppLanguage) {
    val context = LocalContext.current
    val hasMic = remember(context) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MidnightNavy,
        border = BorderStroke(1.dp, StatusEmerald.copy(alpha = 0.4f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Security, contentDescription = null, tint = StatusEmerald, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (language == AppLanguage.BENGALI) "নিরাপত্তা ও অনুমতি মনিটর" else "ANDROID PERMISSION & SAFETY GUARD",
                    style = MaterialTheme.typography.labelMedium,
                    color = StatusEmerald
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                StatusPill(
                    text = if (hasMic) "MIC: GRANTED" else "MIC: ASK ON USE",
                    color = if (hasMic) StatusEmerald else StatusAmber
                )
                StatusPill(text = "ZERO-PERM MEDIASTORE", color = ElectricCyan)
                StatusPill(text = "PAYMENTS / DELETE / PUBLISH: GATED", color = StatusCrimson)
            }
        }
    }
}

@Composable
private fun ToolRegistryPanel(
    language: AppLanguage,
    customToolsState: StreamUiState<List<CustomToolSpec>>,
    testingToolId: String?,
    onRegisterCustomTool: (String, String, String, String, String, String, String, String, Boolean) -> Unit,
    onToggleCustomTool: (CustomToolSpec) -> Unit,
    onDeleteCustomTool: (CustomToolSpec) -> Unit,
    onTestCustomTool: (CustomToolSpec, String) -> Unit
) {
    val customTools = (customToolsState as? StreamUiState.Success)?.data.orEmpty()
    val mergedTools = remember(customTools) { ModularToolRegistry.mergeWithCustomTools(customTools) }
    var showAddDialog by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item(key = "tools_header") {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Build, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(22.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (language == AppLanguage.BENGALI) "মডুলার টুল ইকোসিস্টেম (${mergedTools.size})" else "MODULAR TOOL REGISTRY (${mergedTools.size})",
                            style = MaterialTheme.typography.titleMedium,
                            color = ElectricCyan
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (language == AppLanguage.BENGALI) {
                            "প্রতিটি টুলের ইনপুট/আউটপুট স্কিমা, অনুমতি ও লাইভ স্ট্যাটাস দেখুন। অ্যাপ রিবিল্ড না করেই নতুন HTTPS ওয়েবভুক যোগ করুন।"
                        } else {
                            "Inspect formal input/output schemas, permissions, and honest operational status. Add new HTTPS webhook integrations without rebuilding the app."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }

            items(mergedTools, key = { "${it.name}_${it.customToolId.orEmpty()}" }) { spec ->
                val matchingCustom = spec.customToolId?.let { cid -> customTools.firstOrNull { it.id == cid } }
                ToolSpecCard(
                    spec = spec,
                    customTool = matchingCustom,
                    language = language,
                    isTesting = matchingCustom != null && testingToolId == matchingCustom.id,
                    onToggleCustom = { matchingCustom?.let(onToggleCustomTool) },
                    onDeleteCustom = { matchingCustom?.let(onDeleteCustomTool) },
                    onTestCustom = { matchingCustom?.let { onTestCustomTool(it, "{}") } }
                )
            }
        }

        FloatingActionButton(
            onClick = { showAddDialog = true },
            containerColor = ElectricCyan,
            contentColor = DeepAbyss,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(18.dp)
                .testTag("add_custom_tool_fab")
        ) {
            Icon(Icons.Default.Add, contentDescription = "Register custom HTTPS tool")
        }
    }

    if (showAddDialog) {
        RegisterCustomToolDialog(
            onDismiss = { showAddDialog = false },
            onSave = { name, display, desc, url, method, inSchema, outSchema, perm, reqApproval ->
                onRegisterCustomTool(name, display, desc, url, method, inSchema, outSchema, perm, reqApproval)
                showAddDialog = false
            }
        )
    }
}

@Composable
private fun ToolSpecCard(
    spec: ModularToolSpec,
    customTool: CustomToolSpec?,
    language: AppLanguage,
    isTesting: Boolean,
    onToggleCustom: () -> Unit,
    onDeleteCustom: () -> Unit,
    onTestCustom: () -> Unit
) {
    var showSchema by remember(spec.name, spec.customToolId) { mutableStateOf(false) }
    val statusColor = when (spec.operationalStatus) {
        ToolOperationalStatus.LIVE_CLOUD, ToolOperationalStatus.LIVE_ON_DEVICE -> StatusEmerald
        ToolOperationalStatus.CUSTOM_WEBHOOK -> StatusViolet
        ToolOperationalStatus.NOT_CONNECTED -> StatusAmber
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MidnightNavy,
        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusPill(
                    text = if (language == AppLanguage.BENGALI) spec.operationalStatus.labelBn else spec.operationalStatus.labelEn,
                    color = statusColor
                )
                Spacer(modifier = Modifier.width(6.dp))
                if (spec.requiresApproval) {
                    StatusPill(text = "APPROVAL GATE", color = StatusCrimson)
                }
                Spacer(modifier = Modifier.weight(1f))
                if (customTool != null) {
                    Switch(checked = customTool.enabled, onCheckedChange = { onToggleCustom() })
                    IconButton(onClick = onDeleteCustom) {
                        Icon(Icons.Default.DeleteOutline, contentDescription = "Delete custom tool", tint = StatusCrimson)
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (language == AppLanguage.BENGALI) spec.displayNameBn else spec.displayNameEn,
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary
            )
            Text(
                text = "id: ${spec.name} • ${spec.permissionRequirements}",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                color = ElectricCyan
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(text = spec.description, style = MaterialTheme.typography.bodySmall, color = TextSecondary)

            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { showSchema = !showSchema },
                    border = BorderStroke(1.dp, CobaltPulse.copy(alpha = 0.6f))
                ) {
                    Text(if (showSchema) "Hide Schema" else "I/O Schema", color = CobaltPulse, style = MaterialTheme.typography.labelSmall)
                }

                if (customTool != null && customTool.enabled) {
                    Button(
                        onClick = onTestCustom,
                        enabled = !isTesting,
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = DeepAbyss)
                    ) {
                        if (isTesting) {
                            CircularProgressIndicator(color = DeepAbyss, strokeWidth = 2.dp, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Calling...")
                        } else {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (customTool.requiresApproval) "Request Run" else "Test Call")
                        }
                    }
                }
            }

            if (showSchema) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = DeepAbyss,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = "INPUT: ${spec.inputSchemaJson}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                            color = ElectricCyan
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "OUTPUT: ${spec.outputSchemaJson}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                            color = StatusEmerald
                        )
                        if (!spec.endpointUrl.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "ENDPOINT: ${spec.httpMethod ?: "POST"} ${spec.endpointUrl}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                color = StatusViolet
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RegisterCustomToolDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String, String, String, String, Boolean) -> Unit
) {
    var displayName by rememberSaveable { mutableStateOf("") }
    var endpointUrl by rememberSaveable { mutableStateOf("https://") }
    var description by rememberSaveable { mutableStateOf("") }
    var method by rememberSaveable { mutableStateOf("POST") }
    var inputSchema by rememberSaveable { mutableStateOf("""{"payload":"string"}""") }
    var outputSchema by rememberSaveable { mutableStateOf("""{"status":"ok"}""") }
    var requiresApproval by rememberSaveable { mutableStateOf(true) }

    val validUrl = endpointUrl.trim().startsWith("https://") && endpointUrl.trim().length > 10

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MidnightNavy,
        title = { Text("Register Custom HTTPS Tool", color = ElectricCyan) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = displayName,
                    onValueChange = { if (it.length <= 80) displayName = it },
                    placeholder = { Text("Tool Name (e.g. Zapier Webhook)", color = TextMuted) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("custom_tool_name_input")
                )
                OutlinedTextField(
                    value = endpointUrl,
                    onValueChange = { if (it.length <= 400) endpointUrl = it },
                    placeholder = { Text("https://api.example.com/hook", color = TextMuted) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("custom_tool_url_input")
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { if (it.length <= 280) description = it },
                    placeholder = { Text("What does this webhook do?", color = TextMuted) },
                    minLines = 2,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth().testTag("custom_tool_desc_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("POST", "GET").forEach { m ->
                        FilterChip(
                            selected = method == m,
                            onClick = { method = m },
                            label = { Text(m) }
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Require Approval Gate", color = TextPrimary, style = MaterialTheme.typography.bodySmall)
                    Switch(checked = requiresApproval, onCheckedChange = { requiresApproval = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val slug = displayName.trim().lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "custom_hook" }
                    onSave(
                        slug,
                        displayName.trim(),
                        description.trim().ifBlank { "Custom HTTPS integration" },
                        endpointUrl.trim(),
                        method,
                        inputSchema,
                        outputSchema,
                        "HTTPS Webhook • User Registered",
                        requiresApproval
                    )
                },
                enabled = displayName.isNotBlank() && validUrl,
                colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = DeepAbyss),
                modifier = Modifier.testTag("save_custom_tool_button")
            ) {
                Text("Register")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextSecondary)
            }
        }
    )
}
