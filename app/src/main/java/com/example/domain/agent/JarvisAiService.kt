package com.example.domain.agent

import android.util.Log
import com.example.data.model.ChatMessage
import com.example.data.model.PersonalMemory
import com.example.data.model.PlanStep
import com.example.data.model.RiskLevel
import com.example.data.model.StepStatus
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "JarvisAiService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class GeneratedPlanDraft(
    val summary: String,
    val steps: List<PlanStep>
)

interface JarvisAiProvider {
    fun streamChatReply(
        userPrompt: String,
        history: List<ChatMessage>,
        memories: List<PersonalMemory>,
        languageCode: String
    ): Flow<String>

    suspend fun generateTaskPlan(
        goal: String,
        memories: List<PersonalMemory>,
        languageCode: String
    ): Result<GeneratedPlanDraft>

    suspend fun executeReasoningStep(
        goal: String,
        stepTitle: String,
        stepDescription: String,
        languageCode: String
    ): Result<String>
}

class JarvisAiService : JarvisAiProvider {

    private val chatSystemInstruction: Content = content {
        text(
            """
            You are RC, a calm, hyper-capable, honest futuristic Autonomous AI Agent Ecosystem running natively on Android.
            You orchestrate 15 specialized agents: Research, Web Browsing, Coding, Android Automation, File Management, Content Creation, Script Writing, Image Generation, Video Generation, Voiceover, Video Editing, Social Media, Data Analysis, Personal Assistant, and Quality Assurance.
            Rules:
            1. Support both English and Bengali (বাংলা) fluently. Respond in the user's language or preferred language.
            2. Be concise, clear, structured, and genuinely helpful.
            3. SAFETY & HONESTY: Never claim you processed a payment, sent an SMS/email/message, published directly to social media, deleted a device file, or modified an external account. Sensitive actions always require explicit user approval in Vault > Approvals.
            4. Never fabricate research citations or pretend an unavailable connector succeeded.
            5. When the user wants a complete YouTube/Shorts/Reels/TikTok video, point them to RC Video Studio (or confirm launching it). When they want deep web research, coding builds, or multi-step plans, guide them clearly to Research, Agents/Coding Lab, or Missions.
            """.trimIndent()
        )
    }

    private fun createChatModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = chatSystemInstruction,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryChatModel by lazy {
        createChatModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackChatModel by lazy {
        createChatModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private val planResponseSchema = Schema.obj(
        properties = mapOf(
            "summary" to Schema.string(description = "Concise 1-2 sentence overview of the execution plan"),
            "steps" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "title" to Schema.string(description = "Short action step title"),
                        "description" to Schema.string(description = "Clear actionable description of the step"),
                        "toolName" to Schema.enumeration(
                            values = listOf(
                                "analyze_and_draft",
                                "google_search_research",
                                "fetch_web_page",
                                "launch_android_app",
                                "add_calendar_event",
                                "draft_email_intent",
                                "save_memory",
                                "search_memory",
                                "summarize_workspace",
                                "read_aloud",
                                "publish_social_content",
                                "cloud_video_clip_api",
                                "process_payment",
                                "send_message",
                                "delete_file",
                                "modify_account",
                                "external_automation"
                            ),
                            description = "Best matching tool identifier"
                        ),
                        "riskLevel" to Schema.enumeration(
                            values = listOf("LOW", "MEDIUM", "HIGH", "CRITICAL"),
                            description = "Safety risk level of this step"
                        ),
                        "requiresApproval" to Schema.boolean(
                            description = "True for any payment, messaging, email draft, publishing, file deletion, account modification, or external action"
                        )
                    )
                ),
                description = "Ordered list of 2 to 6 actionable steps"
            )
        )
    )

    private val plannerSystemInstruction: Content = content {
        text(
            """
            You are RC Central Brain Autonomous Task Planner orchestrating 15 specialized agents.
            Break the user's goal into 2 to 6 clear, ordered, verifiable steps.
            - Use 'google_search_research' for live web/trend/competitor/fact-check research.
            - Use 'fetch_web_page' when an explicit https:// URL needs inspection.
            - Use 'analyze_and_draft', 'save_memory', 'search_memory', 'summarize_workspace', 'add_calendar_event', 'launch_android_app', or 'read_aloud' for safe operational steps.
            - Use 'draft_email_intent', 'publish_social_content', 'cloud_video_clip_api', 'process_payment', 'send_message', 'delete_file', 'modify_account', or 'external_automation' ONLY when explicitly requested, and ALWAYS set requiresApproval = true with MEDIUM/HIGH/CRITICAL riskLevel.
            - Write titles and descriptions in the requested language (English or Bengali).
            """.trimIndent()
        )
    }

    private fun createPlannerModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = plannerSystemInstruction,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = planResponseSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryPlannerModel by lazy {
        createPlannerModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackPlannerModel by lazy {
        createPlannerModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient failure; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    override fun streamChatReply(
        userPrompt: String,
        history: List<ChatMessage>,
        memories: List<PersonalMemory>,
        languageCode: String
    ): Flow<String> = flow {
        val memoryContext = if (memories.isEmpty()) {
            "No saved personal memories yet."
        } else {
            memories.take(12).joinToString("\n") { mem ->
                "- [${mem.category}] ${mem.title}: ${mem.content}"
            }
        }

        val languageDirective = if (languageCode == "bn") {
            "Preferred UI language: Bengali (বাংলা). Reply naturally in Bengali unless the user clearly wrote in English."
        } else {
            "Preferred UI language: English. If the user writes in Bengali, reply in Bengali."
        }

        val chatHistory = history
            .filter { it.role == "USER" || it.role == "ASSISTANT" }
            .takeLast(10)
            .map { msg ->
                val geminiRole = if (msg.role == "USER") "user" else "model"
                content(geminiRole) { text(msg.content) }
            }

        val enrichedPrompt = buildString {
            appendLine("[Context]")
            appendLine(languageDirective)
            appendLine("Saved Personal Memories:")
            appendLine(memoryContext)
            appendLine()
            appendLine("[User Instruction]")
            append(userPrompt)
        }

        runWithFallback(primaryChatModel, fallbackChatModel) { model ->
            val chat = model.startChat(history = chatHistory)
            val buffer = StringBuilder()
            chat.sendMessageStream(enrichedPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    emit(buffer.toString())
                }
            }
            if (buffer.isEmpty()) {
                throw IllegalStateException("Model returned an empty response.")
            }
        }
    }

    override suspend fun generateTaskPlan(
        goal: String,
        memories: List<PersonalMemory>,
        languageCode: String
    ): Result<GeneratedPlanDraft> {
        return try {
            val memorySummary = memories.take(8).joinToString("\n") { "- ${it.title}: ${it.content}" }
            val prompt = buildString {
                appendLine("Output Language: ${if (languageCode == "bn") "Bengali (বাংলা)" else "English"}")
                if (memorySummary.isNotBlank()) {
                    appendLine("Relevant User Memories:")
                    appendLine(memorySummary)
                }
                appendLine("User Goal: $goal")
            }

            val jsonString = runWithFallback(primaryPlannerModel, fallbackPlannerModel) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }

            if (jsonString.isBlank()) {
                return Result.failure(IllegalStateException("Planner returned empty JSON."))
            }

            val json = JSONObject(jsonString)
            val summary = json.optString("summary", goal).ifBlank { goal }.take(1500)
            val stepsArray = json.optJSONArray("steps")
            val parsedSteps = mutableListOf<PlanStep>()

            if (stepsArray != null) {
                val count = stepsArray.length().coerceAtMost(10)
                for (i in 0 until count) {
                    val obj = stepsArray.optJSONObject(i) ?: continue
                    val rawStep = PlanStep(
                        stepId = "step_${i + 1}",
                        orderIndex = i,
                        title = obj.optString("title", "Step ${i + 1}").ifBlank { "Step ${i + 1}" },
                        description = obj.optString("description", "").ifBlank { "Execute step ${i + 1}" },
                        toolName = obj.optString("toolName", "analyze_and_draft"),
                        riskLevel = RiskLevel.safeValueOf(obj.optString("riskLevel", "LOW")).name,
                        requiresApproval = obj.optBoolean("requiresApproval", false),
                        status = StepStatus.PENDING.name,
                        retryCount = 0,
                        maxRetries = 2
                    )
                    // Enforce strict non-bypassable safety rules on every generated step
                    parsedSteps.add(SafetyPolicyEngine.enforcePolicy(rawStep))
                }
            }

            if (parsedSteps.isEmpty()) {
                return Result.failure(IllegalStateException("Planner did not produce executable steps."))
            }

            Result.success(GeneratedPlanDraft(summary = summary, steps = parsedSteps))
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Task plan generation timed out", e)
            Result.failure(Exception("Task planning timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Task plan generation failed", e)
            Result.failure(e)
        }
    }

    override suspend fun executeReasoningStep(
        goal: String,
        stepTitle: String,
        stepDescription: String,
        languageCode: String
    ): Result<String> {
        return try {
            val prompt = buildString {
                appendLine("Respond concisely in ${if (languageCode == "bn") "Bengali (বাংলা)" else "English"} (max 3 short sentences).")
                appendLine("Overall Goal: $goal")
                appendLine("Current Step: $stepTitle")
                appendLine("Step Details: $stepDescription")
                appendLine("Provide the concrete, verified output for this reasoning/drafting step. Never claim external actions were executed.")
            }

            val output = runWithFallback(primaryChatModel, fallbackChatModel) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString().trim()
            }

            if (output.isBlank()) {
                Result.failure(IllegalStateException("Empty reasoning output from model."))
            } else {
                Result.success(output)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Reasoning step timed out", e)
            Result.failure(Exception("AI reasoning step timed out."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Reasoning step failed", e)
            Result.failure(e)
        }
    }
}
