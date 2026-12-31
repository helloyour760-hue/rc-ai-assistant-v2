package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.AppLanguage
import com.example.data.model.ResearchMode
import com.example.data.model.ResearchReport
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
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun ResearchWorkspaceScreen(
    language: AppLanguage,
    reportsState: StreamUiState<List<ResearchReport>>,
    isResearching: Boolean,
    onRunResearch: (String, ResearchMode) -> Unit,
    onOpenUrl: (String) -> Unit,
    onDeleteReport: (ResearchReport) -> Unit
) {
    var queryText by rememberSaveable { mutableStateOf("") }
    var selectedMode by remember { mutableStateOf(ResearchMode.TOPIC) }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .background(DeepAbyss)
    ) {
        item(key = "research_header_card") {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MidnightNavy,
                border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.48f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Public,
                            contentDescription = null,
                            tint = ElectricCyan,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (language == AppLanguage.BENGALI) "RC গ্রাউন্ডেড রিসার্চ ইঞ্জিন" else "RC GROUNDED RESEARCH ENGINE",
                            style = MaterialTheme.typography.titleMedium,
                            color = ElectricCyan
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (language == AppLanguage.BENGALI) {
                            "লাইভ গুগল সার্চ গ্রাউন্ডিং ও HTTPS পেজ বিশ্লেষণ—কোনো ভুয়া তথ্যসূত্র তৈরি করা হয় না।"
                        } else {
                            "Powered by live Google Search Grounding & HTTPS page reading. Never fabricates citations or unverified claims."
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
                        ResearchMode.entries.forEach { mode ->
                            FilterChip(
                                selected = selectedMode == mode,
                                onClick = { selectedMode = mode },
                                label = { Text(if (language == AppLanguage.BENGALI) mode.labelBn else mode.labelEn) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ElectricCyan,
                                    selectedLabelColor = DeepAbyss,
                                    containerColor = SlateBlueSurface,
                                    labelColor = TextSecondary
                                ),
                                modifier = Modifier.testTag("research_mode_${mode.name.lowercase()}")
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = queryText,
                        onValueChange = { if (it.length <= 400) queryText = it },
                        placeholder = {
                            Text(
                                text = when (selectedMode) {
                                    ResearchMode.URL_INSPECT -> "https://developer.android.com/..."
                                    ResearchMode.FACT_CHECK -> if (language == AppLanguage.BENGALI) "যাচাই করার দাবিটি লিখুন..." else "Enter claim to fact-check..."
                                    else -> if (language == AppLanguage.BENGALI) "গবেষণার বিষয় লিখুন..." else "Enter topic, trend, or competitor query..."
                                },
                                color = TextMuted
                            )
                        },
                        minLines = 2,
                        maxLines = 3,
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
                            .testTag("research_query_input")
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Button(
                        onClick = {
                            onRunResearch(queryText, selectedMode)
                            queryText = ""
                        },
                        enabled = queryText.isNotBlank() && !isResearching,
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = DeepAbyss),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("run_research_button")
                    ) {
                        if (isResearching) {
                            CircularProgressIndicator(
                                color = DeepAbyss,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(if (language == AppLanguage.BENGALI) "লাইভ সার্চ চলছে..." else "Searching & Verifying Sources...")
                        } else {
                            Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(if (language == AppLanguage.BENGALI) "রিসার্চ চালান" else "Run Grounded Research")
                        }
                    }
                }
            }
        }

        when (reportsState) {
            is StreamUiState.Loading -> {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = ElectricCyan)
                    }
                }
            }

            is StreamUiState.Error -> {
                item {
                    HudEmptyState(icon = Icons.Default.Public, title = "Research Sync Error", body = reportsState.message)
                }
            }

            is StreamUiState.Success -> {
                if (reportsState.data.isEmpty()) {
                    item {
                        HudEmptyState(
                            icon = Icons.Default.Public,
                            title = if (language == AppLanguage.BENGALI) "কোনো রিসার্চ রিপোর্ট নেই" else "No Research Reports Yet",
                            body = if (language == AppLanguage.BENGALI) {
                                "যেকোনো টপিক, ট্রেন্ড, ফ্যাক্ট-চেক বা HTTPS লিংক দিয়ে যাচাইকৃত রিসার্চ রিপোর্ট তৈরি করুন।"
                            } else {
                                "Run a topic, fact-check, trend radar, competitor analysis, or live HTTPS URL inspection above."
                            }
                        )
                    }
                } else {
                    items(reportsState.data, key = { it.id }) { report ->
                        ResearchReportCard(
                            report = report,
                            language = language,
                            onOpenUrl = onOpenUrl,
                            onDelete = { onDeleteReport(report) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ResearchReportCard(
    report: ResearchReport,
    language: AppLanguage,
    onOpenUrl: (String) -> Unit,
    onDelete: () -> Unit
) {
    val mode = ResearchMode.safeValueOf(report.mode)
    val sources = remember(report.sources) { report.parsedSources() }
    val queries = report.searchQueries

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MidnightNavy,
        border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.38f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("research_report_${report.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusPill(
                    text = if (language == AppLanguage.BENGALI) mode.labelBn else mode.labelEn,
                    color = CobaltPulse
                )
                Spacer(modifier = Modifier.width(6.dp))
                StatusPill(
                    text = "${sources.size} VERIFIED SOURCES",
                    color = if (sources.isNotEmpty()) StatusEmerald else StatusAmber
                )
                Spacer(modifier = Modifier.weight(1f))
                IconButton(onClick = onDelete) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = "Delete report", tint = StatusCrimson)
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(text = report.query, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            Spacer(modifier = Modifier.height(6.dp))
            Text(text = report.summary, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)

            if (report.keyFindings.isNotBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(text = "KEY FINDINGS", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                Spacer(modifier = Modifier.height(4.dp))
                Text(text = report.keyFindings, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }

            if (report.competitorAnalysis.isNotBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(text = "COMPETITOR & TREND INSIGHTS", style = MaterialTheme.typography.labelSmall, color = StatusAmber)
                Spacer(modifier = Modifier.height(4.dp))
                Text(text = report.competitorAnalysis, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }

            if (queries.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Search Queries Executed: ${queries.joinToString(" • ")}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
            }

            if (sources.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Verified, contentDescription = null, tint = StatusEmerald, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (language == AppLanguage.BENGALI) "যাচাইকৃত ওয়েব উৎস" else "VERIFIED GROUNDING SOURCES",
                        style = MaterialTheme.typography.labelSmall,
                        color = StatusEmerald
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    sources.take(8).forEach { src ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = SlateBlueSurface,
                            border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.25f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenUrl(src.url) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = src.title,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = src.url,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ElectricCyan,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Default.OpenInNew,
                                    contentDescription = "Open source",
                                    tint = ElectricCyan,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
