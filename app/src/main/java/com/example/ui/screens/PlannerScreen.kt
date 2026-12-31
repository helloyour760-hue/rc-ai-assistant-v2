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
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.GppMaybe
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.JarvisCopy
import com.example.data.model.PlanStatus
import com.example.data.model.PlanStep
import com.example.data.model.RiskLevel
import com.example.data.model.StepStatus
import com.example.data.model.TaskPlan
import com.example.ui.StreamUiState
import com.example.ui.components.HudEmptyState
import com.example.ui.components.RiskBadge
import com.example.ui.components.StatusPill
import com.example.ui.theme.BorderGlow
import com.example.ui.theme.CobaltPulse
import com.example.ui.theme.DeepAbyss
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElevatedConsole
import com.example.ui.theme.MidnightNavy
import com.example.ui.theme.SlateBlueSurface
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusCrimson
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun PlannerScreen(
    copy: JarvisCopy,
    plansState: StreamUiState<List<TaskPlan>>,
    isGeneratingPlan: Boolean,
    executingPlanId: String?,
    onGeneratePlan: (String) -> Unit,
    onRunPlan: (TaskPlan) -> Unit,
    onCancelPlan: (TaskPlan) -> Unit,
    onDeletePlan: (TaskPlan) -> Unit,
    onOpenApprovals: () -> Unit
) {
    var goalInput by rememberSaveable { mutableStateOf("") }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxSize()
            .background(DeepAbyss)
    ) {
        // Header + Goal Composer Card
        item(key = "planner_composer") {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MidnightNavy,
                border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.AccountTree,
                            contentDescription = null,
                            tint = ElectricCyan,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = copy.plannerTitle.uppercase(),
                            style = MaterialTheme.typography.titleMedium,
                            color = ElectricCyan
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = copy.plannerSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = goalInput,
                        onValueChange = { goalInput = it },
                        placeholder = {
                            Text(copy.goalInputHint, color = TextMuted)
                        },
                        minLines = 2,
                        maxLines = 4,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ElectricCyan,
                            unfocusedBorderColor = ElectricCyan.copy(alpha = 0.32f),
                            focusedContainerColor = DeepAbyss,
                            unfocusedContainerColor = DeepAbyss,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            cursorColor = ElectricCyan
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("plan_goal_input")
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Button(
                        onClick = {
                            val clean = goalInput.trim()
                            if (clean.isNotEmpty()) {
                                goalInput = ""
                                onGeneratePlan(clean)
                            }
                        },
                        enabled = goalInput.isNotBlank() && !isGeneratingPlan,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ElectricCyan,
                            contentColor = DeepAbyss
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("generate_plan_button")
                    ) {
                        if (isGeneratingPlan) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = DeepAbyss,
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(copy.generatingPlan)
                        } else {
                            Text(copy.generatePlanButton, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }

        // Plans List
        when (plansState) {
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
                        icon = Icons.Default.ErrorOutline,
                        title = "Planner Sync Error",
                        body = plansState.message
                    )
                }
            }

            is StreamUiState.Success -> {
                val plans = plansState.data
                if (plans.isEmpty()) {
                    item {
                        HudEmptyState(
                            icon = Icons.Default.AccountTree,
                            title = copy.emptyPlansTitle,
                            body = copy.emptyPlansBody
                        )
                    }
                } else {
                    items(plans, key = { it.id }) { plan ->
                        TaskPlanCard(
                            plan = plan,
                            copy = copy,
                            isExecuting = executingPlanId == plan.id,
                            anyExecuting = executingPlanId != null,
                            onRun = { onRunPlan(plan) },
                            onCancel = { onCancelPlan(plan) },
                            onDelete = { onDeletePlan(plan) },
                            onOpenApprovals = onOpenApprovals
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TaskPlanCard(
    plan: TaskPlan,
    copy: JarvisCopy,
    isExecuting: Boolean,
    anyExecuting: Boolean,
    onRun: () -> Unit,
    onCancel: () -> Unit,
    onDelete: () -> Unit,
    onOpenApprovals: () -> Unit
) {
    val status = PlanStatus.safeValueOf(plan.status)
    val steps = plan.parsedSteps()
    val statusColor = when (status) {
        PlanStatus.COMPLETED -> StatusEmerald
        PlanStatus.AWAITING_APPROVAL, PlanStatus.PARTIAL_UNAVAILABLE -> StatusAmber
        PlanStatus.FAILED, PlanStatus.CANCELLED -> StatusCrimson
        PlanStatus.IN_PROGRESS -> ElectricCyan
        PlanStatus.DRAFT -> CobaltPulse
    }

    val isTerminal = status == PlanStatus.COMPLETED || status == PlanStatus.CANCELLED
    val hasAwaitingApproval = status == PlanStatus.AWAITING_APPROVAL ||
        steps.any { StepStatus.safeValueOf(it.status) == StepStatus.AWAITING_APPROVAL }
    val hasRunnableSteps = !isTerminal && steps.any {
        val st = StepStatus.safeValueOf(it.status)
        st == StepStatus.PENDING || st == StepStatus.FAILED_RECOVERABLE
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MidnightNavy,
        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("task_plan_card_${plan.id}")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusPill(text = status.name.replace("_", " "), color = statusColor)
                Text(
                    text = "${(plan.progressFraction * 100).toInt()}% (${plan.completedSteps}/${plan.totalSteps})",
                    style = MaterialTheme.typography.labelMedium,
                    color = ElectricCyan
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = plan.goal,
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary
            )
            if (plan.summary.isNotBlank() && plan.summary != plan.goal) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = plan.summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            LinearProgressIndicator(
                progress = { plan.progressFraction },
                color = statusColor,
                trackColor = MidnightNavy,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(999.dp))
            )

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = copy.stepsLabel,
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary
            )

            Spacer(modifier = Modifier.height(8.dp))

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                steps.forEach { step ->
                    PlanStepRow(step = step)
                }
            }

            if (plan.outcomeSummary.isNotBlank()) {
                Spacer(modifier = Modifier.height(12.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MidnightNavy,
                    border = BorderStroke(1.dp, BorderGlow.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = copy.outcomeLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = ElectricCyan
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = plan.outcomeSummary,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextPrimary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (hasAwaitingApproval) {
                    Button(
                        onClick = onOpenApprovals,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = StatusAmber,
                            contentColor = DeepAbyss
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("open_approvals_from_plan")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Shield,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(copy.tabApprovals)
                    }
                } else if (hasRunnableSteps) {
                    Button(
                        onClick = onRun,
                        enabled = !anyExecuting,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ElectricCyan,
                            contentColor = DeepAbyss
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("run_plan_button")
                    ) {
                        if (isExecuting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = DeepAbyss,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = if (status == PlanStatus.FAILED) Icons.Default.Refresh else Icons.Default.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (status == PlanStatus.FAILED) copy.retryFailedButton else copy.runAutonomousButton,
                                maxLines = 1
                            )
                        }
                    }
                }

                if (!isTerminal) {
                    OutlinedButton(
                        onClick = onCancel,
                        enabled = !isExecuting,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, BorderGlow),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text(copy.cancelPlanButton, color = TextSecondary)
                    }
                }

                TextButton(
                    onClick = onDelete,
                    enabled = !isExecuting,
                    modifier = Modifier.height(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = copy.deletePlanButton,
                        tint = StatusCrimson
                    )
                }
            }
        }
    }
}

@Composable
private fun PlanStepRow(step: PlanStep) {
    val stepStatus = StepStatus.safeValueOf(step.status)
    val risk = RiskLevel.safeValueOf(step.riskLevel)

    val (icon, tint) = when (stepStatus) {
        StepStatus.VERIFIED_SUCCESS -> Icons.Default.CheckCircle to StatusEmerald
        StepStatus.AWAITING_APPROVAL -> Icons.Default.Shield to StatusAmber
        StepStatus.UNAVAILABLE_NOT_EXECUTED -> Icons.Default.GppMaybe to StatusAmber
        StepStatus.BLOCKED_DENIED -> Icons.Default.Cancel to StatusCrimson
        StepStatus.FAILED_RECOVERABLE -> Icons.Default.ErrorOutline to StatusCrimson
        StepStatus.RUNNING -> Icons.Default.Refresh to ElectricCyan
        StepStatus.PENDING -> Icons.Default.Schedule to TextSecondary
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = ElevatedConsole.copy(alpha = 0.72f),
        border = BorderStroke(0.5.dp, tint.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = stepStatus.name,
                    tint = tint,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "${step.orderIndex + 1}. ${step.title}",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    modifier = Modifier.weight(1f)
                )
                RiskBadge(risk = risk)
            }

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = step.description,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusPill(text = step.toolName, color = CobaltPulse)
                if (step.requiresApproval) {
                    StatusPill(text = "APPROVAL GATE", color = StatusAmber)
                }
                if (step.retryCount > 0) {
                    StatusPill(text = "RETRIES ${step.retryCount}/${step.maxRetries}", color = ElectricCyan)
                }
            }

            if (step.outcomeReport.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = step.outcomeReport,
                    style = MaterialTheme.typography.bodySmall,
                    color = tint
                )
            }
            if (step.verificationNote.isNotBlank()) {
                Text(
                    text = step.verificationNote,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
            }
        }
    }
}
