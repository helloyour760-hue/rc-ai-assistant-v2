package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.GppGood
import androidx.compose.material.icons.filled.GppMaybe
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.AppLanguage
import com.example.core.JarvisCopy
import com.example.data.model.ApprovalCategory
import com.example.data.model.ApprovalRequest
import com.example.data.model.ApprovalStatus
import com.example.data.model.RiskLevel
import com.example.ui.StreamUiState
import com.example.ui.components.HudEmptyState
import com.example.ui.components.RiskBadge
import com.example.ui.components.StatusPill
import com.example.ui.theme.BorderGlow
import com.example.ui.theme.CobaltPulse
import com.example.ui.theme.DeepAbyss
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.MidnightNavy
import com.example.ui.theme.SlateBlueSurface
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusAmberContainer
import com.example.ui.theme.StatusCrimson
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun ApprovalsScreen(
    copy: JarvisCopy,
    language: AppLanguage,
    approvalsState: StreamUiState<List<ApprovalRequest>>,
    processingApprovalId: String?,
    onDecideApproval: (ApprovalRequest, Boolean, String) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxSize()
            .background(DeepAbyss)
    ) {
        // Zero-Trust Safety Shield Banner
        item(key = "safety_banner") {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = StatusAmberContainer.copy(alpha = 0.72f),
                border = BorderStroke(1.dp, StatusAmber.copy(alpha = 0.65f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Default.Shield,
                        contentDescription = null,
                        tint = StatusAmber,
                        modifier = Modifier.size(26.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = copy.safetyBannerTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = StatusAmber
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = copy.safetyBannerBody,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextPrimary
                        )
                    }
                }
            }
        }

        when (approvalsState) {
            is StreamUiState.Loading -> {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = ElectricCyan)
                    }
                }
            }

            is StreamUiState.Error -> {
                item {
                    HudEmptyState(
                        icon = Icons.Default.WarningAmber,
                        title = "Approvals Sync Error",
                        body = approvalsState.message
                    )
                }
            }

            is StreamUiState.Success -> {
                val allApprovals = approvalsState.data
                val pending = allApprovals.filter {
                    ApprovalStatus.safeValueOf(it.status) == ApprovalStatus.PENDING
                }
                val history = allApprovals.filter {
                    ApprovalStatus.safeValueOf(it.status) != ApprovalStatus.PENDING
                }

                if (allApprovals.isEmpty()) {
                    item {
                        HudEmptyState(
                            icon = Icons.Default.GppGood,
                            title = copy.emptyApprovalsTitle,
                            body = copy.emptyApprovalsBody
                        )
                    }
                } else {
                    if (pending.isNotEmpty()) {
                        item(key = "pending_header") {
                            Text(
                                text = "${copy.pendingSection} (${pending.size})",
                                style = MaterialTheme.typography.titleSmall,
                                color = StatusAmber
                            )
                        }
                        items(pending, key = { it.id }) { request ->
                            PendingApprovalCard(
                                request = request,
                                copy = copy,
                                language = language,
                                isProcessing = processingApprovalId == request.id,
                                anyProcessing = processingApprovalId != null,
                                onApprove = { note -> onDecideApproval(request, true, note) },
                                onDeny = { note -> onDecideApproval(request, false, note) }
                            )
                        }
                    }

                    if (history.isNotEmpty()) {
                        item(key = "history_header") {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "${copy.historySection} (${history.size})",
                                style = MaterialTheme.typography.titleSmall,
                                color = TextSecondary
                            )
                        }
                        items(history, key = { it.id }) { request ->
                            ApprovalHistoryCard(
                                request = request,
                                copy = copy,
                                language = language
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PendingApprovalCard(
    request: ApprovalRequest,
    copy: JarvisCopy,
    language: AppLanguage,
    isProcessing: Boolean,
    anyProcessing: Boolean,
    onApprove: (String) -> Unit,
    onDeny: (String) -> Unit
) {
    var decisionNote by rememberSaveable(request.id) { mutableStateOf("") }
    val risk = RiskLevel.safeValueOf(request.riskLevel)
    val category = ApprovalCategory.safeValueOf(request.category)
    val borderColor = if (risk == RiskLevel.CRITICAL) StatusCrimson else StatusAmber

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MidnightNavy,
        border = BorderStroke(1.5.dp, borderColor.copy(alpha = 0.78f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("pending_approval_card_${request.id}")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RiskBadge(risk = risk)
                StatusPill(
                    text = if (language == AppLanguage.BENGALI) category.labelBn else category.labelEn,
                    color = CobaltPulse
                )
                Spacer(modifier = Modifier.weight(1f))
                StatusPill(text = request.toolName, color = ElectricCyan)
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = request.actionTitle,
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = request.actionDescription,
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Honest Connector Availability Disclosure
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MidnightNavy,
                border = BorderStroke(
                    1.dp,
                    if (request.toolAvailable) StatusEmerald.copy(alpha = 0.5f) else StatusAmber.copy(alpha = 0.6f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (request.toolAvailable) Icons.Default.GppGood else Icons.Default.GppMaybe,
                        contentDescription = null,
                        tint = if (request.toolAvailable) StatusEmerald else StatusAmber,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = if (request.toolAvailable) {
                                copy.connectorAvailableLabel
                            } else {
                                copy.connectorUnavailableLabel
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (request.toolAvailable) StatusEmerald else StatusAmber
                        )
                        if (!request.toolAvailable) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = copy.noFakeGuarantee,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }

            if (request.parametersSummary.isNotBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "${copy.targetParamsLabel}: ${request.parametersSummary}",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary
                )
            }

            if (request.rationale.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "${copy.rationaleLabel}: ${request.rationale}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = decisionNote,
                onValueChange = { if (it.length <= 500) decisionNote = it },
                placeholder = { Text(copy.decisionNoteHint, color = TextMuted) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ElectricCyan,
                    unfocusedBorderColor = BorderGlow,
                    focusedContainerColor = MidnightNavy,
                    unfocusedContainerColor = MidnightNavy,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { onDeny(decisionNote) },
                    enabled = !anyProcessing,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, StatusCrimson),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("deny_action_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Cancel,
                        contentDescription = null,
                        tint = StatusCrimson,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(copy.denyButton, color = StatusCrimson)
                }

                Button(
                    onClick = { onApprove(decisionNote) },
                    enabled = !anyProcessing,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = StatusEmerald,
                        contentColor = DeepAbyss
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("approve_action_button")
                ) {
                    if (isProcessing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = DeepAbyss,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(copy.approveButton)
                    }
                }
            }
        }
    }
}

@Composable
private fun ApprovalHistoryCard(
    request: ApprovalRequest,
    copy: JarvisCopy,
    language: AppLanguage
) {
    val status = ApprovalStatus.safeValueOf(request.status)
    val category = ApprovalCategory.safeValueOf(request.category)
    val statusColor = if (status == ApprovalStatus.APPROVED) StatusEmerald else StatusCrimson

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MidnightNavy,
        border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.32f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatusPill(text = status.name, color = statusColor)
                StatusPill(
                    text = if (language == AppLanguage.BENGALI) category.labelBn else category.labelEn,
                    color = CobaltPulse
                )
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = request.toolName,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = request.actionTitle,
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary
            )
            if (request.decisionNote.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Note: ${request.decisionNote}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
            if (request.executionResult.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MidnightNavy,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = copy.executionReportLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = ElectricCyan
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = request.executionResult,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextPrimary
                        )
                    }
                }
            }
        }
    }
}
