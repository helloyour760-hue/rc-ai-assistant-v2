package com.example.ui.screens

import android.annotation.SuppressLint
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.core.AppLanguage
import com.example.data.model.CodePlatform
import com.example.data.model.CodeProject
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

@Composable
fun CodingLabPanel(
    language: AppLanguage,
    codeProjectsState: StreamUiState<List<CodeProject>>,
    isGeneratingCode: Boolean,
    debuggingProjectId: String?,
    onGenerateCode: (CodePlatform, String) -> Unit,
    onDebugProject: (CodeProject, String) -> Unit,
    onExportProject: (CodeProject) -> Unit,
    onDeleteProject: (CodeProject) -> Unit
) {
    var selectedPlatform by remember { mutableStateOf(CodePlatform.WEB) }
    var promptText by rememberSaveable { mutableStateOf("") }
    var debugTarget by remember { mutableStateOf<CodeProject?>(null) }
    var previewHtmlProject by remember { mutableStateOf<CodeProject?>(null) }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .background(DeepAbyss)
    ) {
        item(key = "coding_lab_builder") {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MidnightNavy,
                border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Code,
                            contentDescription = null,
                            tint = ElectricCyan,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (language == AppLanguage.BENGALI) "কোডিং ও ডেভেলপমেন্ট এজেন্ট" else "CODING & DEVELOPMENT LAB",
                            style = MaterialTheme.typography.titleMedium,
                            color = ElectricCyan
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (language == AppLanguage.BENGALI) {
                            "অ্যান্ড্রয়েড/Kotlin অ্যাপ, রেসপন্সিভ ওয়েবসাইট (লাইভ প্রিভিউসহ) ও অটোমেশন স্ক্রিপ্ট তৈরি ও ডিবাগ করুন।"
                        } else {
                            "Architect Android/Kotlin apps, interactive HTML/CSS/JS websites (with sandboxed live preview), scripts, test plans, and AI bug fixes."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CodePlatform.entries.forEach { platform ->
                            FilterChip(
                                selected = selectedPlatform == platform,
                                onClick = { selectedPlatform = platform },
                                label = {
                                    Text(if (language == AppLanguage.BENGALI) platform.labelBn else platform.labelEn)
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ElectricCyan,
                                    selectedLabelColor = DeepAbyss,
                                    containerColor = SlateBlueSurface,
                                    labelColor = TextSecondary
                                ),
                                modifier = Modifier.testTag("code_platform_${platform.name.lowercase()}")
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = promptText,
                        onValueChange = { if (it.length <= 800) promptText = it },
                        placeholder = {
                            Text(
                                text = if (language == AppLanguage.BENGALI) {
                                    "যেমন: ডার্ক মোডসহ একটি পমোডোরো টাইমার ওয়েবসাইট তৈরি করো..."
                                } else {
                                    "e.g. Build a futuristic portfolio landing page with interactive project filter..."
                                },
                                color = TextMuted
                            )
                        },
                        minLines = 2,
                        maxLines = 4,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ElectricCyan,
                            unfocusedBorderColor = ElectricCyan.copy(alpha = 0.35f),
                            focusedContainerColor = DeepAbyss,
                            unfocusedContainerColor = DeepAbyss,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("coding_prompt_input")
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Button(
                        onClick = {
                            onGenerateCode(selectedPlatform, promptText)
                            promptText = ""
                        },
                        enabled = promptText.isNotBlank() && !isGeneratingCode,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ElectricCyan,
                            contentColor = DeepAbyss
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("generate_code_button")
                    ) {
                        if (isGeneratingCode) {
                            CircularProgressIndicator(
                                color = DeepAbyss,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(if (language == AppLanguage.BENGALI) "কোড তৈরি হচ্ছে..." else "Building Code Workspace...")
                        } else {
                            Icon(Icons.Default.Terminal, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(if (language == AppLanguage.BENGALI) "প্রোজেক্ট তৈরি করুন" else "Build & Architect Project")
                        }
                    }
                }
            }
        }

        when (codeProjectsState) {
            is StreamUiState.Loading -> {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = ElectricCyan)
                    }
                }
            }

            is StreamUiState.Error -> {
                item {
                    HudEmptyState(
                        icon = Icons.Default.Code,
                        title = "Coding Lab Sync Error",
                        body = codeProjectsState.message
                    )
                }
            }

            is StreamUiState.Success -> {
                if (codeProjectsState.data.isEmpty()) {
                    item {
                        HudEmptyState(
                            icon = Icons.Default.Code,
                            title = if (language == AppLanguage.BENGALI) "কোনো কোড প্রোজেক্ট নেই" else "No Code Workspaces Yet",
                            body = if (language == AppLanguage.BENGALI) {
                                "উপরে আপনার অ্যাপ বা ওয়েবসাইটের আইডিয়া লিখুন—RC কোডিং এজেন্ট সম্পূর্ণ ফাইল ও টেস্ট প্ল্যান তৈরি করবে।"
                            } else {
                                "Describe an Android screen, responsive website, or script above to generate multi-file source code and test plans."
                            }
                        )
                    }
                } else {
                    items(codeProjectsState.data, key = { it.id }) { project ->
                        CodeProjectCard(
                            project = project,
                            language = language,
                            isDebugging = debuggingProjectId == project.id,
                            onPreviewWeb = { previewHtmlProject = project },
                            onOpenDebug = { debugTarget = project },
                            onExport = { onExportProject(project) },
                            onDelete = { onDeleteProject(project) }
                        )
                    }
                }
            }
        }
    }

    val targetForDebug = debugTarget
    if (targetForDebug != null) {
        var issueText by rememberSaveable(targetForDebug.id) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { debugTarget = null },
            containerColor = MidnightNavy,
            title = { Text("Debug / Improve: ${targetForDebug.name}", color = ElectricCyan) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Paste an error log, stack trace, or feature improvement request. RC Coding Agent will diagnose the root cause and patch the project files.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    OutlinedTextField(
                        value = issueText,
                        onValueChange = { if (it.length <= 1500) issueText = it },
                        placeholder = { Text("Paste stack trace or improvement request...", color = TextMuted) },
                        minLines = 3,
                        maxLines = 6,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("debug_issue_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDebugProject(targetForDebug, issueText)
                        debugTarget = null
                    },
                    enabled = issueText.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = DeepAbyss),
                    modifier = Modifier.testTag("apply_debug_fix_button")
                ) {
                    Text("Analyze & Fix")
                }
            },
            dismissButton = {
                TextButton(onClick = { debugTarget = null }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }

    val htmlProject = previewHtmlProject
    if (htmlProject != null) {
        SandboxedWebPreviewDialog(
            project = htmlProject,
            onDismiss = { previewHtmlProject = null }
        )
    }
}

@Composable
private fun CodeProjectCard(
    project: CodeProject,
    language: AppLanguage,
    isDebugging: Boolean,
    onPreviewWeb: () -> Unit,
    onOpenDebug: () -> Unit,
    onExport: () -> Unit,
    onDelete: () -> Unit
) {
    val files = remember(project.files) { project.parsedFiles() }
    var selectedFileIndex by remember(project.id, files.size) { mutableIntStateOf(0) }
    var showTestPlan by remember(project.id) { mutableStateOf(false) }

    val platform = CodePlatform.safeValueOf(project.platform)
    val hasHtmlPreview = files.any { it.path.endsWith(".html", ignoreCase = true) }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MidnightNavy,
        border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("code_project_${project.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusPill(
                    text = if (language == AppLanguage.BENGALI) platform.labelBn else platform.labelEn,
                    color = StatusViolet
                )
                Spacer(modifier = Modifier.width(6.dp))
                StatusPill(text = "${files.size} FILES", color = ElectricCyan)
                Spacer(modifier = Modifier.weight(1f))
                IconButton(onClick = onExport) {
                    Icon(Icons.Default.Share, contentDescription = "Export code", tint = ElectricCyan)
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = "Delete project", tint = StatusCrimson)
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(text = project.name, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            Spacer(modifier = Modifier.height(4.dp))
            Text(text = project.summary, style = MaterialTheme.typography.bodySmall, color = TextSecondary)

            if (project.debugNotes.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = SlateBlueSurface,
                    border = BorderStroke(1.dp, StatusEmerald.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Last Fix Diagnosis: ${project.debugNotes}",
                        style = MaterialTheme.typography.bodySmall,
                        color = StatusEmerald,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            if (files.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    files.forEachIndexed { idx, file ->
                        FilterChip(
                            selected = selectedFileIndex == idx,
                            onClick = { selectedFileIndex = idx },
                            label = { Text(file.path, style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CobaltPulse,
                                selectedLabelColor = TextPrimary,
                                containerColor = DeepAbyss,
                                labelColor = TextSecondary
                            )
                        )
                    }
                }

                val activeFile = files.getOrNull(selectedFileIndex) ?: files.first()
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = DeepAbyss,
                    border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.22f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .horizontalScroll(rememberScrollState())
                            .padding(10.dp)
                    ) {
                        Text(
                            text = activeFile.content,
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                            color = TextPrimary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (hasHtmlPreview) {
                    Button(
                        onClick = onPreviewWeb,
                        colors = ButtonDefaults.buttonColors(containerColor = StatusEmerald, contentColor = DeepAbyss),
                        modifier = Modifier.testTag("preview_web_${project.id}")
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Live Preview")
                    }
                }

                OutlinedButton(
                    onClick = onOpenDebug,
                    enabled = !isDebugging,
                    border = BorderStroke(1.dp, StatusAmber.copy(alpha = 0.7f)),
                    modifier = Modifier.testTag("debug_code_${project.id}")
                ) {
                    if (isDebugging) {
                        CircularProgressIndicator(
                            color = StatusAmber,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Fixing...", color = StatusAmber)
                    } else {
                        Icon(Icons.Default.BugReport, contentDescription = null, tint = StatusAmber, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Debug / Fix", color = StatusAmber)
                    }
                }

                if (project.testPlan.isNotBlank()) {
                    OutlinedButton(
                        onClick = { showTestPlan = !showTestPlan },
                        border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.5f))
                    ) {
                        Text(if (showTestPlan) "Hide Test Plan" else "Test Plan", color = ElectricCyan)
                    }
                }
            }

            if (showTestPlan && project.testPlan.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = SlateBlueSurface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = project.testPlan,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextPrimary,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun SandboxedWebPreviewDialog(
    project: CodeProject,
    onDismiss: () -> Unit
) {
    val files = remember(project.files) { project.parsedFiles() }
    val combinedHtml = remember(files) {
        val htmlFile = files.firstOrNull { it.path.endsWith(".html", ignoreCase = true) }?.content.orEmpty()
        val cssFiles = files.filter { it.path.endsWith(".css", ignoreCase = true) }.joinToString("\n") { it.content }
        val jsFiles = files.filter { it.path.endsWith(".js", ignoreCase = true) }.joinToString("\n") { it.content }
        var output = htmlFile.ifBlank { "<html><body style='background:#02050C;color:#F0F8FF;padding:24px;'>No index.html found.</body></html>" }
        if (cssFiles.isNotBlank() && !output.contains(cssFiles.take(40))) {
            output = output.replace("</head>", "<style>$cssFiles</style></head>", ignoreCase = true)
        }
        if (jsFiles.isNotBlank() && !output.contains(jsFiles.take(40))) {
            output = output.replace("</body>", "<script>$jsFiles</script></body>", ignoreCase = true)
        }
        output
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MidnightNavy,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Sandboxed Preview: ${project.name}", color = ElectricCyan, modifier = Modifier.weight(1f))
            }
        },
        text = {
            Surface(
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(420.dp)
            ) {
                AndroidView(
                    factory = { ctx ->
                        WebView(ctx).apply {
                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(
                                    view: WebView?,
                                    request: WebResourceRequest?
                                ): Boolean {
                                    val target = request?.url?.toString().orEmpty()
                                    val allowed = target.startsWith("https://rc.local/") || target == "about:blank"
                                    return !allowed
                                }
                            }
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = false
                            settings.javaScriptCanOpenWindowsAutomatically = false
                            settings.setSupportMultipleWindows(false)
                            // Strict Play-safe WebView sandbox settings
                            settings.allowFileAccess = false
                            settings.allowContentAccess = false
                            settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                            loadDataWithBaseURL("https://rc.local/", combinedHtml, "text/html", "UTF-8", null)
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = DeepAbyss)
            ) {
                Text("Close Preview")
            }
        }
    )
}
