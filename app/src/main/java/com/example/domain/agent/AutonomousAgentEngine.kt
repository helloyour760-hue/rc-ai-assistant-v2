package com.example.domain.agent

import com.example.data.model.ApprovalRequest
import com.example.data.model.LogLevel
import com.example.data.model.PersonalMemory
import com.example.data.model.PlanStatus
import com.example.data.model.PlanStep
import com.example.data.model.RiskLevel
import com.example.data.model.StepStatus
import com.example.data.model.TaskPlan
import com.example.data.repository.EcosystemDataStore
import com.example.data.repository.JarvisDataStore
import kotlinx.coroutines.delay

class AutonomousAgentEngine(
    private val dataStore: JarvisDataStore,
    private val aiService: JarvisAiService,
    private val toolExecutor: JarvisToolExecutor,
    private val ecosystemStore: EcosystemDataStore? = null
) {
    private suspend fun emitLog(
        userId: String,
        agentId: String,
        agentName: String,
        level: LogLevel,
        title: String,
        detail: String,
        relatedId: String? = null
    ) {
        ecosystemStore?.appendLog(
            userId = userId,
            missionId = relatedId.orEmpty(),
            agentId = agentId,
            agentName = agentName,
            toolName = "",
            level = level,
            message = if (detail.isBlank()) title else "$title — $detail",
            verified = level == LogLevel.SUCCESS
        )
    }

    suspend fun createPlanFromGoal(
        userId: String,
        goal: String,
        memories: List<PersonalMemory>,
        languageCode: String
    ): Result<String> {
        emitLog(
            userId = userId,
            agentId = "central_brain",
            agentName = "RC Central Brain",
            level = LogLevel.INFO,
            title = "Decomposing autonomous mission",
            detail = goal.take(300)
        )
        val draftResult = aiService.generateTaskPlan(
            goal = goal,
            memories = memories,
            languageCode = languageCode
        )
        return draftResult.fold(
            onSuccess = { draft ->
                val created = dataStore.createPlan(
                    userId = userId,
                    goal = goal,
                    summary = draft.summary,
                    language = languageCode,
                    steps = draft.steps
                )
                created.onSuccess { planId ->
                    emitLog(
                        userId = userId,
                        agentId = "central_brain",
                        agentName = "RC Central Brain",
                        level = LogLevel.SUCCESS,
                        title = "Execution plan created (${draft.steps.size} steps)",
                        detail = draft.summary.take(350),
                        relatedId = planId
                    )
                }
                created
            },
            onFailure = { err ->
                emitLog(
                    userId = userId,
                    agentId = "central_brain",
                    agentName = "RC Central Brain",
                    level = LogLevel.ERROR,
                    title = "Plan decomposition failed",
                    detail = err.localizedMessage ?: "Unknown planner error"
                )
                Result.failure(err)
            }
        )
    }

    /**
     * Executes pending or recoverable steps sequentially with specialized agent delegation,
     * live execution logs, automatic retry, verification, and mandatory halt on any step
     * requiring explicit user approval.
     */
    suspend fun executePlan(
        userId: String,
        plan: TaskPlan,
        languageCode: String
    ): Result<String> {
        val currentStatus = PlanStatus.safeValueOf(plan.status)
        if (currentStatus == PlanStatus.COMPLETED || currentStatus == PlanStatus.CANCELLED) {
            return Result.success(plan.outcomeSummary)
        }

        val mutableSteps = plan.parsedSteps().toMutableList()
        if (mutableSteps.isEmpty()) {
            return Result.failure(IllegalStateException("Plan has no steps."))
        }

        emitLog(
            userId = userId,
            agentId = "central_brain",
            agentName = "RC Central Brain",
            level = LogLevel.INFO,
            title = "Started mission execution",
            detail = "Goal: ${plan.goal.take(260)} (${mutableSteps.size} steps)",
            relatedId = plan.id
        )

        dataStore.updatePlanProgress(
            userId = userId,
            planId = plan.id,
            status = PlanStatus.IN_PROGRESS,
            steps = mutableSteps,
            outcomeSummary = if (languageCode == "bn") "ধাপসমূহ কার্যকর ও যাচাই চলছে..." else "Executing and verifying approved steps..."
        )

        var pausedForApproval = false

        for (index in mutableSteps.indices) {
            val step = mutableSteps[index]
            val stepStatus = StepStatus.safeValueOf(step.status)
            if (stepStatus == StepStatus.VERIFIED_SUCCESS ||
                stepStatus == StepStatus.UNAVAILABLE_NOT_EXECUTED ||
                stepStatus == StepStatus.BLOCKED_DENIED
            ) {
                continue
            }

            if (stepStatus == StepStatus.AWAITING_APPROVAL) {
                pausedForApproval = true
                break
            }

            val enforcedStep = SafetyPolicyEngine.enforcePolicy(step)
            val assignedAgent = SpecializedAgentsCatalog.matchAgentForTool(enforcedStep.toolName)

            if (enforcedStep.requiresApproval) {
                val toolDef = SafetyPolicyEngine.getTool(enforcedStep.toolName)
                dataStore.createApprovalRequest(
                    userId = userId,
                    actionTitle = enforcedStep.title,
                    actionDescription = enforcedStep.description,
                    toolName = toolDef.name,
                    category = toolDef.category,
                    riskLevel = RiskLevel.safeValueOf(enforcedStep.riskLevel),
                    parametersSummary = "Plan: ${plan.goal.take(120)} | Agent: ${assignedAgent.nameEn} | Tool: ${toolDef.name}",
                    rationale = if (languageCode == "bn") {
                        "এই ধাপে সংবেদনশীল টুল (${toolDef.displayNameBn}) প্রয়োজন, তাই আপনার স্পষ্ট অনুমোদন ছাড়া এটি চালানো হয়নি।"
                    } else {
                        "This step requires a protected tool (${toolDef.displayNameEn}) and is paused pending your explicit approval."
                    },
                    toolAvailable = toolDef.availableInV1,
                    linkedPlanId = plan.id,
                    linkedStepId = enforcedStep.stepId
                )

                emitLog(
                    userId = userId,
                    agentId = assignedAgent.id,
                    agentName = assignedAgent.nameEn,
                    level = LogLevel.APPROVAL,
                    title = "Paused at Approval Gate: ${enforcedStep.title}",
                    detail = "Protected tool '${toolDef.name}' (${enforcedStep.riskLevel}) requires explicit human sign-off.",
                    relatedId = plan.id
                )

                mutableSteps[index] = enforcedStep.copy(
                    status = StepStatus.AWAITING_APPROVAL.name,
                    verificationNote = if (languageCode == "bn") "অনুমোদন গেটে অপেক্ষমাণ" else "Paused at Approval Gate (${assignedAgent.nameEn})",
                    outcomeReport = if (languageCode == "bn") {
                        "ভল্ট > অনুমোদন ট্যাবে গিয়ে অনুমোদন বা প্রত্যাখ্যান করুন।"
                    } else {
                        "Review and approve or deny in Vault > Approvals."
                    }
                )
                pausedForApproval = true
                dataStore.updatePlanProgress(
                    userId = userId,
                    planId = plan.id,
                    status = PlanStatus.AWAITING_APPROVAL,
                    steps = mutableSteps,
                    outcomeSummary = buildOutcomeReport(mutableSteps, languageCode, paused = true)
                )
                break
            }

            // Delegate to specialized agent with retry and QA verification
            val executedStep = executeStepWithRetry(
                userId = userId,
                planId = plan.id,
                planGoal = plan.goal,
                allSteps = mutableSteps,
                stepIndex = index,
                agent = assignedAgent,
                languageCode = languageCode
            )
            mutableSteps[index] = executedStep
        }

        val finalStatus = computePlanStatus(mutableSteps, pausedForApproval)
        val report = buildOutcomeReport(mutableSteps, languageCode, pausedForApproval)
        dataStore.updatePlanProgress(
            userId = userId,
            planId = plan.id,
            status = finalStatus,
            steps = mutableSteps,
            outcomeSummary = report
        )

        emitLog(
            userId = userId,
            agentId = "quality_assurance_agent",
            agentName = "Quality Assurance Agent",
            level = if (finalStatus == PlanStatus.COMPLETED) LogLevel.SUCCESS else LogLevel.WARNING,
            title = "Mission verification: ${finalStatus.name}",
            detail = report,
            relatedId = plan.id
        )
        return Result.success(report)
    }

    private suspend fun executeStepWithRetry(
        userId: String,
        planId: String,
        planGoal: String,
        allSteps: MutableList<PlanStep>,
        stepIndex: Int,
        agent: SpecializedAgentProfile,
        languageCode: String
    ): PlanStep {
        var step = allSteps[stepIndex]
        val maxRetries = step.maxRetries.coerceIn(1, 3)

        for (attempt in 0..maxRetries) {
            step = step.copy(
                status = StepStatus.RUNNING.name,
                retryCount = attempt,
                verificationNote = if (attempt == 0) {
                    if (languageCode == "bn") "${agent.nameBn} কাজ করছে..." else "${agent.nameEn} executing..."
                } else {
                    if (languageCode == "bn") "পুনরায় চেষ্টা #$attempt..." else "${agent.nameEn} retrying #$attempt..."
                }
            )
            allSteps[stepIndex] = step
            dataStore.updatePlanProgress(
                userId = userId,
                planId = planId,
                status = PlanStatus.IN_PROGRESS,
                steps = allSteps,
                outcomeSummary = "${agent.nameEn}: ${step.title}..."
            )

            emitLog(
                userId = userId,
                agentId = agent.id,
                agentName = agent.nameEn,
                level = if (attempt == 0) LogLevel.INFO else LogLevel.RETRY,
                title = if (attempt == 0) "Step ${stepIndex + 1}: ${step.title}" else "Retry #$attempt: ${step.title}",
                detail = "Tool: ${step.toolName} • ${step.description.take(220)}",
                relatedId = planId
            )

            when (val result = toolExecutor.execute(userId, step, planGoal, languageCode)) {
                is ToolExecutionResult.VerifiedSuccess -> {
                    emitLog(
                        userId = userId,
                        agentId = agent.id,
                        agentName = agent.nameEn,
                        level = LogLevel.SUCCESS,
                        title = "Verified: ${step.title}",
                        detail = "${result.verificationNote} — ${result.summary.take(260)}",
                        relatedId = planId
                    )
                    return step.copy(
                        status = StepStatus.VERIFIED_SUCCESS.name,
                        verificationNote = "${agent.nameEn} • ${result.verificationNote}",
                        outcomeReport = result.summary
                    )
                }

                is ToolExecutionResult.UnavailableNotExecuted -> {
                    emitLog(
                        userId = userId,
                        agentId = agent.id,
                        agentName = agent.nameEn,
                        level = LogLevel.WARNING,
                        title = "Not Executed (Unavailable): ${step.title}",
                        detail = result.reason,
                        relatedId = planId
                    )
                    return step.copy(
                        status = StepStatus.UNAVAILABLE_NOT_EXECUTED.name,
                        verificationNote = "Connector unavailable (not executed)",
                        outcomeReport = result.reason
                    )
                }

                is ToolExecutionResult.RecoverableFailure -> {
                    if (attempt < maxRetries) {
                        delay(450L * (attempt + 1))
                    } else {
                        emitLog(
                            userId = userId,
                            agentId = agent.id,
                            agentName = agent.nameEn,
                            level = LogLevel.ERROR,
                            title = "Failed after $maxRetries retries: ${step.title}",
                            detail = result.reason,
                            relatedId = planId
                        )
                        return step.copy(
                            status = StepStatus.FAILED_RECOVERABLE.name,
                            verificationNote = "Failed after $maxRetries retries",
                            outcomeReport = result.reason
                        )
                    }
                }
            }
        }
        return step
    }

    /**
     * Processes an explicit user approval or denial decision and truthfully updates
     * both the ApprovalRequest audit record and any linked TaskPlan step.
     */
    suspend fun processApprovalDecision(
        userId: String,
        approval: ApprovalRequest,
        approved: Boolean,
        decisionNote: String,
        languageCode: String
    ): Result<String> {
        val assignedAgent = SpecializedAgentsCatalog.matchAgentForTool(approval.toolName)

        if (!approved) {
            val deniedMessage = if (languageCode == "bn") {
                "ব্যবহারকারী কর্তৃক প্রত্যাখ্যাত। কোনো কাজ সম্পাদিত হয়নি।"
            } else {
                "Denied by user. Action was cancelled and NOT executed."
            }
            val resolveResult = dataStore.resolveApproval(
                userId = userId,
                approvalId = approval.id,
                approved = false,
                decisionNote = decisionNote,
                executionResult = deniedMessage
            )
            if (resolveResult.isFailure) return Result.failure(resolveResult.exceptionOrNull()!!)

            emitLog(
                userId = userId,
                agentId = assignedAgent.id,
                agentName = assignedAgent.nameEn,
                level = LogLevel.WARNING,
                title = "Approval Denied: ${approval.actionTitle}",
                detail = deniedMessage,
                relatedId = approval.linkedPlanId ?: approval.id
            )

            updateLinkedPlanStepAfterApproval(
                userId = userId,
                approval = approval,
                newStepStatus = StepStatus.BLOCKED_DENIED,
                verificationNote = "Blocked by explicit user denial",
                outcomeReport = deniedMessage,
                languageCode = languageCode
            )
            return Result.success(deniedMessage)
        }

        // User explicitly APPROVED: execute tool honestly via JarvisToolExecutor
        val syntheticDescription = if (approval.toolName == "custom_webhook") {
            approval.parametersSummary.ifBlank { "{}" }
        } else {
            approval.actionDescription
        }
        val syntheticStep = PlanStep(
            stepId = approval.linkedStepId.orEmpty().ifBlank { approval.id },
            title = approval.actionTitle,
            description = syntheticDescription,
            toolName = approval.toolName,
            riskLevel = approval.riskLevel,
            requiresApproval = true
        )

        val execResult = toolExecutor.execute(
            userId = userId,
            step = syntheticStep,
            planGoal = approval.actionTitle,
            languageCode = languageCode
        )

        val (reportText, nextStepStatus, verifyNote) = when (execResult) {
            is ToolExecutionResult.VerifiedSuccess -> Triple(
                execResult.summary,
                StepStatus.VERIFIED_SUCCESS,
                execResult.verificationNote
            )

            is ToolExecutionResult.UnavailableNotExecuted -> Triple(
                execResult.reason,
                StepStatus.UNAVAILABLE_NOT_EXECUTED,
                "Approved by user, but connector unavailable — NOT executed"
            )

            is ToolExecutionResult.RecoverableFailure -> Triple(
                execResult.reason,
                StepStatus.FAILED_RECOVERABLE,
                "Approved by user, but execution failed: ${execResult.reason}"
            )
        }

        val resolveResult = dataStore.resolveApproval(
            userId = userId,
            approvalId = approval.id,
            approved = true,
            decisionNote = decisionNote,
            executionResult = reportText
        )
        if (resolveResult.isFailure) return Result.failure(resolveResult.exceptionOrNull()!!)

        emitLog(
            userId = userId,
            agentId = assignedAgent.id,
            agentName = assignedAgent.nameEn,
            level = if (nextStepStatus == StepStatus.VERIFIED_SUCCESS) LogLevel.SUCCESS else LogLevel.WARNING,
            title = "Approval Resolved: ${approval.actionTitle}",
            detail = "$verifyNote • $reportText",
            relatedId = approval.linkedPlanId ?: approval.id
        )

        updateLinkedPlanStepAfterApproval(
            userId = userId,
            approval = approval,
            newStepStatus = nextStepStatus,
            verificationNote = verifyNote,
            outcomeReport = reportText,
            languageCode = languageCode
        )

        return Result.success(reportText)
    }

    private suspend fun updateLinkedPlanStepAfterApproval(
        userId: String,
        approval: ApprovalRequest,
        newStepStatus: StepStatus,
        verificationNote: String,
        outcomeReport: String,
        languageCode: String
    ) {
        val planId = approval.linkedPlanId ?: return
        val stepId = approval.linkedStepId ?: return
        val plan = dataStore.getPlanById(userId, planId).getOrNull() ?: return
        val planStatus = PlanStatus.safeValueOf(plan.status)
        if (planStatus == PlanStatus.COMPLETED || planStatus == PlanStatus.CANCELLED) return

        val updatedSteps = plan.parsedSteps().map { step ->
            if (step.stepId == stepId) {
                step.copy(
                    status = newStepStatus.name,
                    verificationNote = verificationNote,
                    outcomeReport = outcomeReport
                )
            } else step
        }

        val hasMorePending = updatedSteps.any { StepStatus.safeValueOf(it.status) == StepStatus.PENDING }
        val nextPlanStatus = if (hasMorePending) {
            PlanStatus.IN_PROGRESS
        } else {
            computePlanStatus(updatedSteps, pausedForApproval = false)
        }

        dataStore.updatePlanProgress(
            userId = userId,
            planId = planId,
            status = nextPlanStatus,
            steps = updatedSteps,
            outcomeSummary = buildOutcomeReport(updatedSteps, languageCode, paused = false)
        )
    }

    private fun computePlanStatus(steps: List<PlanStep>, pausedForApproval: Boolean): PlanStatus {
        if (pausedForApproval) return PlanStatus.AWAITING_APPROVAL
        val statuses = steps.map { StepStatus.safeValueOf(it.status) }
        return when {
            statuses.all { it == StepStatus.VERIFIED_SUCCESS } -> PlanStatus.COMPLETED
            statuses.any { it == StepStatus.FAILED_RECOVERABLE } -> PlanStatus.FAILED
            statuses.any { it == StepStatus.UNAVAILABLE_NOT_EXECUTED || it == StepStatus.BLOCKED_DENIED } -> PlanStatus.PARTIAL_UNAVAILABLE
            statuses.any { it == StepStatus.AWAITING_APPROVAL } -> PlanStatus.AWAITING_APPROVAL
            else -> PlanStatus.IN_PROGRESS
        }
    }

    private fun buildOutcomeReport(
        steps: List<PlanStep>,
        languageCode: String,
        paused: Boolean
    ): String {
        val verified = steps.count { StepStatus.safeValueOf(it.status) == StepStatus.VERIFIED_SUCCESS }
        val awaiting = steps.count { StepStatus.safeValueOf(it.status) == StepStatus.AWAITING_APPROVAL }
        val unavailable = steps.count { StepStatus.safeValueOf(it.status) == StepStatus.UNAVAILABLE_NOT_EXECUTED }
        val denied = steps.count { StepStatus.safeValueOf(it.status) == StepStatus.BLOCKED_DENIED }
        val failed = steps.count { StepStatus.safeValueOf(it.status) == StepStatus.FAILED_RECOVERABLE }

        return if (languageCode == "bn") {
            buildString {
                append("যাচাইকৃত: $verified/${steps.size}")
                if (paused || awaiting > 0) append(" • অনুমোদনের অপেক্ষায়: $awaiting")
                if (unavailable > 0) append(" • অসংযুক্ত (সম্পাদিত নয়): $unavailable")
                if (denied > 0) append(" • প্রত্যাখ্যাত: $denied")
                if (failed > 0) append(" • ব্যর্থ: $failed")
            }
        } else {
            buildString {
                append("Verified: $verified/${steps.size}")
                if (paused || awaiting > 0) append(" • Awaiting approval: $awaiting")
                if (unavailable > 0) append(" • Unavailable (not executed): $unavailable")
                if (denied > 0) append(" • Denied: $denied")
                if (failed > 0) append(" • Failed: $failed")
            }
        }
    }
}
