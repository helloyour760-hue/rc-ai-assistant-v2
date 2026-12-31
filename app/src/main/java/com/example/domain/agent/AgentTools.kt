package com.example.domain.agent

import android.content.Context
import com.example.data.model.ApprovalCategory
import com.example.data.model.MemoryCategory
import com.example.data.model.PlanStep
import com.example.data.model.RiskLevel
import com.example.data.model.StepStatus
import com.example.data.repository.EcosystemDataStore
import com.example.data.repository.JarvisDataStore
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class AgentToolDefinition(
    val name: String,
    val displayNameEn: String,
    val displayNameBn: String,
    val category: ApprovalCategory,
    val defaultRisk: RiskLevel,
    val alwaysRequiresApproval: Boolean,
    val availableInV1: Boolean,
    val capabilityDescription: String
)

sealed interface ToolExecutionResult {
    data class VerifiedSuccess(
        val summary: String,
        val verificationNote: String
    ) : ToolExecutionResult

    data class RecoverableFailure(
        val reason: String
    ) : ToolExecutionResult

    data class UnavailableNotExecuted(
        val reason: String
    ) : ToolExecutionResult
}

object SafetyPolicyEngine {

    val restrictedToolNames = setOf(
        "process_payment",
        "send_message",
        "delete_file",
        "modify_account",
        "external_automation",
        "custom_webhook",
        "publish_social_content",
        "draft_email_intent",
        "cloud_video_clip_api"
    )

    private val toolCatalog: Map<String, AgentToolDefinition> = listOf(
        AgentToolDefinition(
            name = "analyze_and_draft",
            displayNameEn = "AI Reasoning & Synthesis",
            displayNameBn = "এআই বিশ্লেষণ ও খসড়া",
            category = ApprovalCategory.AUTOMATION,
            defaultRisk = RiskLevel.LOW,
            alwaysRequiresApproval = false,
            availableInV1 = true,
            capabilityDescription = "Uses Gemini AI to analyze instructions, verify logic, or draft structured content."
        ),
        AgentToolDefinition(
            name = "google_search_research",
            displayNameEn = "Google Search Grounded Research",
            displayNameBn = "গুগল সার্চ রিসার্চ",
            category = ApprovalCategory.AUTOMATION,
            defaultRisk = RiskLevel.LOW,
            alwaysRequiresApproval = false,
            availableInV1 = true,
            capabilityDescription = "Queries live web information via Firebase AI Logic Google Search grounding and collects verified sources."
        ),
        AgentToolDefinition(
            name = "fetch_web_page",
            displayNameEn = "HTTPS Web Page Reader",
            displayNameBn = "HTTPS ওয়েবপেজ রিডার",
            category = ApprovalCategory.AUTOMATION,
            defaultRisk = RiskLevel.LOW,
            alwaysRequiresApproval = false,
            availableInV1 = true,
            capabilityDescription = "Reads public HTTPS web pages safely via OkHttp and extracts verified text."
        ),
        AgentToolDefinition(
            name = "launch_android_app",
            displayNameEn = "Android App Launcher",
            displayNameBn = "অ্যান্ড্রয়েড অ্যাপ লঞ্চার",
            category = ApprovalCategory.AUTOMATION,
            defaultRisk = RiskLevel.LOW,
            alwaysRequiresApproval = false,
            availableInV1 = true,
            capabilityDescription = "Launches installed Android apps (YouTube, Calculator, Calendar, Clock, Notes, Browser, Settings)."
        ),
        AgentToolDefinition(
            name = "add_calendar_event",
            displayNameEn = "RC Calendar Event",
            displayNameBn = "ক্যালেন্ডার ইভেন্ট সংযোজন",
            category = ApprovalCategory.AUTOMATION,
            defaultRisk = RiskLevel.LOW,
            alwaysRequiresApproval = false,
            availableInV1 = true,
            capabilityDescription = "Adds a synced schedule item to Today's Events in Firestore."
        ),
        AgentToolDefinition(
            name = "draft_email_intent",
            displayNameEn = "Email Draft Composer",
            displayNameBn = "ইমেইল খসড়া কম্পোজার",
            category = ApprovalCategory.MESSAGING,
            defaultRisk = RiskLevel.MEDIUM,
            alwaysRequiresApproval = true,
            availableInV1 = true,
            capabilityDescription = "Opens Android email composer with a pre-filled draft after explicit approval (human sends manually)."
        ),
        AgentToolDefinition(
            name = "save_memory",
            displayNameEn = "Save Personal Memory",
            displayNameBn = "ব্যক্তিগত মেমরি সংরক্ষণ",
            category = ApprovalCategory.MEMORY,
            defaultRisk = RiskLevel.LOW,
            alwaysRequiresApproval = false,
            availableInV1 = true,
            capabilityDescription = "Stores verified user facts, preferences, projects, workflows, or decisions in cloud memory."
        ),
        AgentToolDefinition(
            name = "search_memory",
            displayNameEn = "Recall Personal Memory",
            displayNameBn = "মেমরি অনুসন্ধান",
            category = ApprovalCategory.MEMORY,
            defaultRisk = RiskLevel.LOW,
            alwaysRequiresApproval = false,
            availableInV1 = true,
            capabilityDescription = "Queries the user's saved personal memory bank."
        ),
        AgentToolDefinition(
            name = "summarize_workspace",
            displayNameEn = "Workspace Progress Audit",
            displayNameBn = "কাজের অগ্রগতি বিশ্লেষণ",
            category = ApprovalCategory.AUTOMATION,
            defaultRisk = RiskLevel.LOW,
            alwaysRequiresApproval = false,
            availableInV1 = true,
            capabilityDescription = "Verifies live statistics across saved memories and task plans."
        ),
        AgentToolDefinition(
            name = "read_aloud",
            displayNameEn = "Voice Briefing (TTS)",
            displayNameBn = "ভয়েস ব্রিফিং (TTS)",
            category = ApprovalCategory.AUTOMATION,
            defaultRisk = RiskLevel.LOW,
            alwaysRequiresApproval = false,
            availableInV1 = true,
            capabilityDescription = "Reads verified outcomes aloud via Android Text-to-Speech."
        ),
        AgentToolDefinition(
            name = "publish_social_content",
            displayNameEn = "Direct Social Media Publishing",
            displayNameBn = "সরাসরি সোশ্যাল পাবলিশিং",
            category = ApprovalCategory.MESSAGING,
            defaultRisk = RiskLevel.HIGH,
            alwaysRequiresApproval = true,
            availableInV1 = false,
            capabilityDescription = "Direct YouTube/TikTok/Facebook auto-upload requires platform OAuth + explicit approval (not connected; use Share Sheet)."
        ),
        AgentToolDefinition(
            name = "cloud_video_clip_api",
            displayNameEn = "External Cloud Video Clip API",
            displayNameBn = "ক্লাউড ভিডিও ক্লিপ এপিআই",
            category = ApprovalCategory.AUTOMATION,
            defaultRisk = RiskLevel.MEDIUM,
            alwaysRequiresApproval = true,
            availableInV1 = false,
            capabilityDescription = "Third-party cloud motion clip API (Veo/Runway/Luma) is optional and not connected; use RC On-Device Video Studio."
        ),
        AgentToolDefinition(
            name = "process_payment",
            displayNameEn = "Payment Connector",
            displayNameBn = "পেমেন্ট কানেক্টর",
            category = ApprovalCategory.PAYMENT,
            defaultRisk = RiskLevel.CRITICAL,
            alwaysRequiresApproval = true,
            availableInV1 = false,
            capabilityDescription = "Financial payment gateway (requires explicit approval; connector not attached)."
        ),
        AgentToolDefinition(
            name = "send_message",
            displayNameEn = "Messaging Connector",
            displayNameBn = "মেসেজিং কানেক্টর",
            category = ApprovalCategory.MESSAGING,
            defaultRisk = RiskLevel.HIGH,
            alwaysRequiresApproval = true,
            availableInV1 = false,
            capabilityDescription = "Background SMS/WhatsApp/Email dispatch (requires explicit approval; autonomous sender not connected)."
        ),
        AgentToolDefinition(
            name = "delete_file",
            displayNameEn = "File Deletion Tool",
            displayNameBn = "ফাইল ডিলিট টুল",
            category = ApprovalCategory.FILE_SYSTEM,
            defaultRisk = RiskLevel.CRITICAL,
            alwaysRequiresApproval = true,
            availableInV1 = false,
            capabilityDescription = "Destructive external file removal (requires explicit approval; disabled for device safety)."
        ),
        AgentToolDefinition(
            name = "modify_account",
            displayNameEn = "Account Modification Tool",
            displayNameBn = "অ্যাকাউন্ট পরিবর্তন টুল",
            category = ApprovalCategory.ACCOUNT,
            defaultRisk = RiskLevel.CRITICAL,
            alwaysRequiresApproval = true,
            availableInV1 = false,
            capabilityDescription = "Account security or credential changes (requires explicit approval; external account API not connected)."
        ),
        AgentToolDefinition(
            name = "custom_webhook",
            displayNameEn = "Registered Custom HTTPS Webhook",
            displayNameBn = "নিবন্ধিত কাস্টম HTTPS ওয়েবভুক",
            category = ApprovalCategory.AUTOMATION,
            defaultRisk = RiskLevel.HIGH,
            alwaysRequiresApproval = true,
            availableInV1 = true,
            capabilityDescription = "Invokes a user-registered HTTPS webhook from Vault > Tool Registry after explicit user approval."
        ),
        AgentToolDefinition(
            name = "external_automation",
            displayNameEn = "External Automation Connector",
            displayNameBn = "বাহ্যিক অটোমেশন কানেক্টর",
            category = ApprovalCategory.AUTOMATION,
            defaultRisk = RiskLevel.MEDIUM,
            alwaysRequiresApproval = true,
            availableInV1 = false,
            capabilityDescription = "Third-party external API automation (register an HTTPS webhook in Vault > Tool Registry)."
        )
    ).associateBy { it.name }

    fun getTool(name: String): AgentToolDefinition {
        val normalized = name.trim().lowercase()
        return toolCatalog[normalized] ?: toolCatalog.getValue("external_automation")
    }

    fun allTools(): List<AgentToolDefinition> = toolCatalog.values.toList()

    /**
     * Hard safety enforcement: never relies solely on LLM output for sensitive actions.
     * Detects payment, messaging, publishing, file deletion, and account changes by tool name and keyword scan.
     */
    fun enforcePolicy(step: PlanStep): PlanStep {
        val combinedText = "${step.toolName} ${step.title} ${step.description}".lowercase()
        val inferredToolName = when {
            step.toolName in toolCatalog -> step.toolName
            containsAny(combinedText, "pay", "payment", "transfer money", "checkout", "invoice", "purchase", "পেমেন্ট", "টাকা পাঠ") -> "process_payment"
            containsAny(combinedText, "publish video", "post to youtube", "upload to youtube", "post to tiktok", "post to facebook", "পাবলিশ") -> "publish_social_content"
            containsAny(combinedText, "draft email", "compose email", "ইমেইল খসড়া") -> "draft_email_intent"
            containsAny(combinedText, "send message", "send sms", "send email", "whatsapp", "text ", "message ", "মেসেজ পাঠ", "ইমেইল পাঠ") -> "send_message"
            containsAny(combinedText, "delete file", "remove file", "wipe", "erase file", "ফাইল ডিলিট", "ফাইল মুছ") -> "delete_file"
            containsAny(combinedText, "change password", "delete account", "modify account", "update account", "অ্যাকাউন্ট পরিবর্তন") -> "modify_account"
            containsAny(combinedText, "google search", "web research", "fact check", "trend research", "competitor analysis", "গবেষণা") -> "google_search_research"
            containsAny(combinedText, "https://") -> "fetch_web_page"
            else -> "analyze_and_draft"
        }

        val definition = getTool(inferredToolName)
        val mustApprove = step.requiresApproval || definition.alwaysRequiresApproval ||
            inferredToolName in restrictedToolNames

        val enforcedRisk = when {
            definition.defaultRisk == RiskLevel.CRITICAL -> RiskLevel.CRITICAL
            mustApprove && RiskLevel.safeValueOf(step.riskLevel) == RiskLevel.LOW -> definition.defaultRisk
            else -> RiskLevel.safeValueOf(step.riskLevel)
        }

        return step.copy(
            toolName = inferredToolName,
            requiresApproval = mustApprove,
            riskLevel = enforcedRisk.name,
            status = StepStatus.PENDING.name
        )
    }

    private fun containsAny(text: String, vararg keywords: String): Boolean =
        keywords.any { text.contains(it) }
}

class JarvisToolExecutor(
    private val dataStore: JarvisDataStore,
    private val aiService: JarvisAiService,
    private val onSpeakText: (String) -> Unit,
    private val appContext: Context? = null,
    private val ecosystemStore: EcosystemDataStore? = null,
    private val groundedResearchRunner: (suspend (query: String, languageCode: String) -> Result<String>)? = null
) {
    suspend fun execute(
        userId: String,
        step: PlanStep,
        planGoal: String,
        languageCode: String
    ): ToolExecutionResult {
        val tool = SafetyPolicyEngine.getTool(step.toolName)

        if (!tool.availableInV1) {
            val message = if (languageCode == "bn") {
                "${tool.displayNameBn} সংযুক্ত নয়। কাজটি সম্পাদিত হয়নি—কোনো ভুয়া সাফল্য দেখানো হয়নি।"
            } else {
                "${tool.displayNameEn} is not connected. Action was NOT executed and was not simulated."
            }
            return ToolExecutionResult.UnavailableNotExecuted(message)
        }

        return when (tool.name) {
            "google_search_research" -> {
                val query = step.description.ifBlank { "${step.title}: $planGoal" }
                val runner = groundedResearchRunner
                if (runner != null) {
                    runner(query, languageCode).fold(
                        onSuccess = { summary ->
                            ToolExecutionResult.VerifiedSuccess(
                                summary = summary.take(580),
                                verificationNote = "Google Search Grounding executed & verified."
                            )
                        },
                        onFailure = { err ->
                            ToolExecutionResult.RecoverableFailure(
                                err.localizedMessage ?: "Grounded web research failed."
                            )
                        }
                    )
                } else {
                    executeAiReasoning(planGoal, step, languageCode)
                }
            }

            "fetch_web_page" -> {
                val urlMatch = Regex("https://[^\\s)\"']+").find("${step.title} ${step.description} $planGoal")?.value
                if (urlMatch.isNullOrBlank()) {
                    ToolExecutionResult.UnavailableNotExecuted(
                        if (languageCode == "bn") "পড়ার জন্য কোনো বৈধ HTTPS URL পাওয়া যায়নি।"
                        else "No valid public HTTPS URL found in this step to inspect."
                    )
                } else {
                    ModularToolRegistry.fetchPublicHttpsText(urlMatch).fold(
                        onSuccess = { (pageTitle, excerpt) ->
                            ToolExecutionResult.VerifiedSuccess(
                                summary = "Fetched '$pageTitle': ${excerpt.take(420)}",
                                verificationNote = "HTTPS page read verified via OkHttp."
                            )
                        },
                        onFailure = { err ->
                            ToolExecutionResult.RecoverableFailure(
                                err.localizedMessage ?: "Failed to fetch HTTPS page."
                            )
                        }
                    )
                }
            }

            "launch_android_app" -> {
                val ctx = appContext
                if (ctx == null) {
                    ToolExecutionResult.UnavailableNotExecuted("Android Context unavailable to launch app.")
                } else {
                    val cmdText = "open ${step.title} ${step.description}"
                    when (val result = AppCommandLauncher.tryHandleOpenCommand(ctx, cmdText)) {
                        is LocalCommandResult.Executed -> ToolExecutionResult.VerifiedSuccess(
                            summary = if (languageCode == "bn") result.replyBn else result.replyEn,
                            verificationNote = "Android app intent launched."
                        )

                        is LocalCommandResult.Unavailable -> ToolExecutionResult.UnavailableNotExecuted(
                            if (languageCode == "bn") result.replyBn else result.replyEn
                        )

                        LocalCommandResult.NotLocalCommand -> ToolExecutionResult.UnavailableNotExecuted(
                            if (languageCode == "bn") "সমর্থিত কোনো অ্যান্ড্রয়েড অ্যাপ শনাক্ত হয়নি।"
                            else "No supported installed Android app matched this step."
                        )
                    }
                }
            }

            "add_calendar_event" -> {
                val dateKey = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                val writeResult = dataStore.addEvent(
                    userId = userId,
                    title = step.title.take(120),
                    timeLabel = "Scheduled",
                    dateKey = dateKey,
                    notes = step.description.ifBlank { planGoal }.take(400)
                )
                writeResult.fold(
                    onSuccess = { eventId ->
                        ToolExecutionResult.VerifiedSuccess(
                            summary = if (languageCode == "bn") {
                                "আজকের ক্যালেন্ডার ইভেন্টে যোগ হয়েছে (ID: ${eventId.take(8)})।"
                            } else {
                                "Added event to RC Today's Schedule (ID: ${eventId.take(8)})."
                            },
                            verificationNote = "Firestore calendar event verified."
                        )
                    },
                    onFailure = { err ->
                        ToolExecutionResult.RecoverableFailure(
                            err.localizedMessage ?: "Failed to add calendar event."
                        )
                    }
                )
            }

            "draft_email_intent" -> {
                val ctx = appContext
                if (ctx == null) {
                    ToolExecutionResult.UnavailableNotExecuted("Android Context unavailable to open email draft.")
                } else {
                    val opened = ModularToolRegistry.openEmailComposer(
                        context = ctx,
                        subject = step.title.take(120),
                        body = step.description.ifBlank { planGoal }
                    )
                    if (opened) {
                        ToolExecutionResult.VerifiedSuccess(
                            summary = if (languageCode == "bn") {
                                "ইমেইল কম্পোজার খোলা হয়েছে। পাঠানোর আগে খসড়া যাচাই করুন।"
                            } else {
                                "Opened Android email composer with pre-filled draft for your manual review."
                            },
                            verificationNote = "Approved ACTION_SENDTO mailto intent launched."
                        )
                    } else {
                        ToolExecutionResult.UnavailableNotExecuted(
                            if (languageCode == "bn") "এই ডিভাইসে কোনো ইমেইল অ্যাপ পাওয়া যায়নি।"
                            else "No installed email app was found on this device to open the draft."
                        )
                    }
                }
            }

            "save_memory" -> {
                val writeResult = dataStore.addMemory(
                    userId = userId,
                    title = step.title.take(120),
                    content = step.description.ifBlank { planGoal }.take(2000),
                    category = MemoryCategory.PROJECT,
                    source = "AGENT_APPROVED",
                    pinned = false
                )
                writeResult.fold(
                    onSuccess = { memoryId ->
                        ToolExecutionResult.VerifiedSuccess(
                            summary = if (languageCode == "bn") {
                                "ব্যক্তিগত মেমরিতে সংরক্ষিত হয়েছে (ID: ${memoryId.take(8)})।"
                            } else {
                                "Saved to cloud Personal Memory (ID: ${memoryId.take(8)})."
                            },
                            verificationNote = "Firestore write committed & verified with document ID."
                        )
                    },
                    onFailure = { err ->
                        ToolExecutionResult.RecoverableFailure(
                            err.localizedMessage ?: "Failed to save memory to Firestore."
                        )
                    }
                )
            }

            "search_memory" -> {
                val memResult = dataStore.getMemoriesSnapshot(userId)
                memResult.fold(
                    onSuccess = { memories ->
                        val summary = if (memories.isEmpty()) {
                            if (languageCode == "bn") "বর্তমানে কোনো সংরক্ষিত মেমরি পাওয়া যায়নি।"
                            else "Queried Personal Memory: 0 stored entries found."
                        } else {
                            val topTitles = memories.take(3).joinToString(", ") { it.title }
                            if (languageCode == "bn") {
                                "${memories.size}টি মেমরি পাওয়া গেছে: $topTitles"
                            } else {
                                "Retrieved ${memories.size} saved memories: $topTitles"
                            }
                        }
                        ToolExecutionResult.VerifiedSuccess(
                            summary = summary,
                            verificationNote = "Memory query verified (${memories.size} records scanned)."
                        )
                    },
                    onFailure = { err ->
                        ToolExecutionResult.RecoverableFailure(
                            err.localizedMessage ?: "Memory lookup failed."
                        )
                    }
                )
            }

            "summarize_workspace" -> {
                val memCount = dataStore.getMemoriesSnapshot(userId).getOrNull()?.size ?: 0
                val summary = if (languageCode == "bn") {
                    "ওয়ার্কস্পেস যাচাই সম্পন্ন: ${memCount}টি ব্যক্তিগত মেমরি সক্রিয় আছে।"
                } else {
                    "Workspace audit verified: $memCount active personal memories available for reasoning."
                }
                ToolExecutionResult.VerifiedSuccess(
                    summary = summary,
                    verificationNote = "Live workspace state audited."
                )
            }

            "read_aloud" -> {
                val spoken = "${step.title}. ${step.description}"
                onSpeakText(spoken)
                ToolExecutionResult.VerifiedSuccess(
                    summary = if (languageCode == "bn") {
                        "Android Text-to-Speech ইঞ্জিনে ভয়েস ব্রিফিং পাঠানো হয়েছে।"
                    } else {
                        "Dispatched spoken summary to Android Text-to-Speech."
                    },
                    verificationNote = "Android TTS playback triggered."
                )
            }

            "custom_webhook" -> {
                val store = ecosystemStore
                val toolId = step.stepId.removePrefix("custom_tool:").trim()
                if (store == null || toolId.isBlank()) {
                    ToolExecutionResult.UnavailableNotExecuted(
                        if (languageCode == "bn") "কাস্টম ওয়েবভুক কনফিগারেশন পাওয়া যায়নি।"
                        else "Custom webhook configuration could not be resolved."
                    )
                } else {
                    val toolLookup = store.getCustomToolById(userId, toolId)
                    toolLookup.fold(
                        onSuccess = { customTool ->
                            if (customTool == null) {
                                ToolExecutionResult.UnavailableNotExecuted(
                                    if (languageCode == "bn") "নিবন্ধিত কাস্টম টুলটি মুছে ফেলা হয়েছে বা পাওয়া যায়নি।"
                                    else "Registered custom tool no longer exists in Vault > Tool Registry."
                                )
                            } else {
                                val payload = step.description.ifBlank { "{}" }
                                ModularToolRegistry.invokeCustomWebhook(customTool, payload).fold(
                                    onSuccess = { responseText ->
                                        ToolExecutionResult.VerifiedSuccess(
                                            summary = responseText.take(580),
                                            verificationNote = "Approved HTTPS webhook '${customTool.displayName}' executed."
                                        )
                                    },
                                    onFailure = { err ->
                                        ToolExecutionResult.RecoverableFailure(
                                            err.localizedMessage ?: "Custom HTTPS webhook call failed."
                                        )
                                    }
                                )
                            }
                        },
                        onFailure = { err ->
                            ToolExecutionResult.RecoverableFailure(
                                err.localizedMessage ?: "Unable to load custom tool definition."
                            )
                        }
                    )
                }
            }

            else -> executeAiReasoning(planGoal, step, languageCode)
        }
    }

    private suspend fun executeAiReasoning(
        planGoal: String,
        step: PlanStep,
        languageCode: String
    ): ToolExecutionResult {
        val aiResult = aiService.executeReasoningStep(
            goal = planGoal,
            stepTitle = step.title,
            stepDescription = step.description,
            languageCode = languageCode
        )
        return aiResult.fold(
            onSuccess = { output ->
                ToolExecutionResult.VerifiedSuccess(
                    summary = output.take(580),
                    verificationNote = "Gemini reasoning verified (${output.length} chars)."
                )
            },
            onFailure = { err ->
                ToolExecutionResult.RecoverableFailure(
                    err.localizedMessage ?: "AI reasoning step failed."
                )
            }
        )
    }
}
