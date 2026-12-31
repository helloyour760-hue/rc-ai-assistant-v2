package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class MessageRole {
    USER, ASSISTANT, SYSTEM;

    companion object {
        fun safeValueOf(raw: String?): MessageRole =
            entries.firstOrNull { it.name == raw } ?: ASSISTANT
    }
}

enum class InputSource {
    TEXT, VOICE, AGENT;

    companion object {
        fun safeValueOf(raw: String?): InputSource =
            entries.firstOrNull { it.name == raw } ?: TEXT
    }
}

enum class MemoryCategory(val labelEn: String, val labelBn: String) {
    PREFERENCE("Preference", "পছন্দ"),
    FACT("Fact", "তথ্য"),
    GOAL("Goal", "লক্ষ্য"),
    ROUTINE("Routine", "রুটিন"),
    CONTACT_NOTE("Contact Note", "যোগাযোগ নোট"),
    PROJECT("Project", "প্রোজেক্ট"),
    WORKFLOW("Workflow", "ওয়ার্কফ্লো"),
    DECISION("Decision", "সিদ্ধান্ত");

    companion object {
        fun safeValueOf(raw: String?): MemoryCategory =
            entries.firstOrNull { it.name == raw } ?: FACT
    }
}

enum class PlanStatus {
    DRAFT,
    IN_PROGRESS,
    AWAITING_APPROVAL,
    COMPLETED,
    PARTIAL_UNAVAILABLE,
    FAILED,
    CANCELLED;

    companion object {
        fun safeValueOf(raw: String?): PlanStatus =
            entries.firstOrNull { it.name == raw } ?: DRAFT
    }
}

enum class StepStatus {
    PENDING,
    RUNNING,
    AWAITING_APPROVAL,
    VERIFIED_SUCCESS,
    FAILED_RECOVERABLE,
    UNAVAILABLE_NOT_EXECUTED,
    BLOCKED_DENIED;

    companion object {
        fun safeValueOf(raw: String?): StepStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class RiskLevel {
    LOW, MEDIUM, HIGH, CRITICAL;

    companion object {
        fun safeValueOf(raw: String?): RiskLevel =
            entries.firstOrNull { it.name == raw } ?: LOW
    }
}

enum class ApprovalCategory(val labelEn: String, val labelBn: String) {
    PAYMENT("Payment", "পেমেন্ট"),
    MESSAGING("Messaging", "মেসেজিং"),
    FILE_SYSTEM("File System", "ফাইল সিস্টেম"),
    ACCOUNT("Account", "অ্যাকাউন্ট"),
    MEMORY("Memory", "মেমরি"),
    AUTOMATION("Automation", "অটোমেশন");

    companion object {
        fun safeValueOf(raw: String?): ApprovalCategory =
            entries.firstOrNull { it.name == raw } ?: AUTOMATION
    }
}

enum class ApprovalStatus {
    PENDING, APPROVED, DENIED;

    companion object {
        fun safeValueOf(raw: String?): ApprovalStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Commander",
    val preferredLanguage: String = "en",
    val ttsAutoSpeak: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val role: String = MessageRole.USER.name,
    val content: String = "",
    val language: String = "en",
    val inputSource: String = InputSource.TEXT.name,
    val linkedPlanId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PersonalMemory(
    @DocumentId val id: String = "",
    val title: String = "",
    val content: String = "",
    val category: String = MemoryCategory.FACT.name,
    val source: String = "USER",
    val pinned: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PlanStep(
    val stepId: String = "",
    val orderIndex: Int = 0,
    val title: String = "",
    val description: String = "",
    val toolName: String = "none",
    val riskLevel: String = RiskLevel.LOW.name,
    val requiresApproval: Boolean = false,
    val status: String = StepStatus.PENDING.name,
    val retryCount: Int = 0,
    val maxRetries: Int = 2,
    val verificationNote: String = "",
    val outcomeReport: String = ""
) {
    fun toMap(): Map<String, Any> = mapOf(
        "stepId" to stepId.take(64),
        "orderIndex" to orderIndex,
        "title" to title.take(160),
        "description" to description.take(600),
        "toolName" to toolName.take(80),
        "riskLevel" to riskLevel,
        "requiresApproval" to requiresApproval,
        "status" to status,
        "retryCount" to retryCount,
        "maxRetries" to maxRetries,
        "verificationNote" to verificationNote.take(400),
        "outcomeReport" to outcomeReport.take(600)
    )

    companion object {
        fun fromMap(map: Map<*, *>): PlanStep = PlanStep(
            stepId = (map["stepId"] as? String).orEmpty(),
            orderIndex = (map["orderIndex"] as? Number)?.toInt() ?: 0,
            title = (map["title"] as? String).orEmpty(),
            description = (map["description"] as? String).orEmpty(),
            toolName = (map["toolName"] as? String) ?: "none",
            riskLevel = (map["riskLevel"] as? String) ?: RiskLevel.LOW.name,
            requiresApproval = (map["requiresApproval"] as? Boolean) ?: false,
            status = (map["status"] as? String) ?: StepStatus.PENDING.name,
            retryCount = (map["retryCount"] as? Number)?.toInt() ?: 0,
            maxRetries = (map["maxRetries"] as? Number)?.toInt() ?: 2,
            verificationNote = (map["verificationNote"] as? String).orEmpty(),
            outcomeReport = (map["outcomeReport"] as? String).orEmpty()
        )
    }
}

@Keep
@IgnoreExtraProperties
data class TaskPlan(
    @DocumentId val id: String = "",
    val goal: String = "",
    val summary: String = "",
    val language: String = "en",
    val status: String = PlanStatus.DRAFT.name,
    val completedSteps: Int = 0,
    val totalSteps: Int = 1,
    val steps: List<Map<String, Any>> = emptyList(),
    val outcomeSummary: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun parsedSteps(): List<PlanStep> =
        steps.map { PlanStep.fromMap(it) }.sortedBy { it.orderIndex }

    val progressFraction: Float
        get() = if (totalSteps <= 0) 0f else (completedSteps.toFloat() / totalSteps.toFloat()).coerceIn(0f, 1f)
}

@Keep
@IgnoreExtraProperties
data class ApprovalRequest(
    @DocumentId val id: String = "",
    val actionTitle: String = "",
    val actionDescription: String = "",
    val toolName: String = "",
    val category: String = ApprovalCategory.AUTOMATION.name,
    val riskLevel: String = RiskLevel.HIGH.name,
    val parametersSummary: String = "",
    val rationale: String = "",
    val toolAvailable: Boolean = false,
    val status: String = ApprovalStatus.PENDING.name,
    val decisionNote: String = "",
    val executionResult: String = "",
    val linkedPlanId: String? = null,
    val linkedStepId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CalendarEvent(
    @DocumentId val id: String = "",
    val title: String = "",
    val timeLabel: String = "",
    val dateKey: String = "",
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ReminderItem(
    @DocumentId val id: String = "",
    val title: String = "",
    val timeLabel: String = "",
    val completed: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

internal fun buildCreateTimestampFields(): Map<String, Any> = mapOf(
    "createdAt" to FieldValue.serverTimestamp(),
    "updatedAt" to FieldValue.serverTimestamp()
)
