package com.example.domain.research

import android.util.Log
import com.example.data.model.ResearchMode
import com.example.data.model.VerifiedSource
import com.example.domain.agent.ModularToolRegistry
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.GenerateContentResponse
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout

private const val TAG = "ResearchEngineService"
private const val PRIMARY_TIMEOUT_MS = 28_000L
private const val FALLBACK_TIMEOUT_MS = 38_000L

data class GroundedResearchOutcome(
    val query: String,
    val mode: ResearchMode,
    val summary: String,
    val keyFindings: String,
    val competitorAnalysis: String,
    val searchQueriesUsed: List<String>,
    val verifiedSources: List<VerifiedSource>,
    val groundedWithLiveSearch: Boolean
)

class ResearchEngineService {

    private val researchInstruction: Content = content {
        text(
            """
            You are RC's Grounded Research & Fact-Checking Engine.
            CRITICAL HONESTY RULES:
            1. Rely ONLY on verified information from Google Search grounding results or explicitly supplied fetched webpage text.
            2. NEVER invent URLs, papers, statistics, quotes, or citations.
            3. If information is uncertain, incomplete, or unverified by search results, explicitly say so.
            4. Structure your response cleanly using these exact section headers:
               [SUMMARY]
               (2-4 concise sentences answering the core question)
               [KEY FINDINGS]
               (Bullet points with concrete facts, dates, or verified insights)
               [COMPETITOR & TREND ANALYSIS]
               (Bullet points analyzing competing approaches, trends, gaps, or verification caveats)
            """.trimIndent()
        )
    }

    private fun createGroundedModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = researchInstruction,
            tools = listOf(Tool.googleSearch()),
            generationConfig = generationConfig {
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private fun createUrlAnalysisModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = researchInstruction,
            generationConfig = generationConfig {
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primarySearchModel by lazy {
        createGroundedModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackSearchModel by lazy {
        createGroundedModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private val primaryUrlModel by lazy {
        createUrlAnalysisModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackUrlModel by lazy {
        createUrlAnalysisModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || Regex("\\b(?:400|401|403)\\b").containsMatchIn(msg)) return false
            return Regex("\\b(?:429|503|504)\\b").containsMatchIn(msg) ||
                listOf("unavailable", "overloaded", "quota", "rate limit", "resource exhausted").any { it in msg }
        }
        return false
    }

    private suspend fun executeWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        prompt: String
    ): GenerateContentResponse {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { primary.generateContent(prompt) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary research model timed out; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(TAG, "Primary research model hit transient failure; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { fallback.generateContent(prompt) }
    }

    suspend fun runResearch(
        query: String,
        mode: ResearchMode,
        languageCode: String
    ): Result<GroundedResearchOutcome> {
        val cleanQuery = query.trim()
        if (cleanQuery.isEmpty()) {
            return Result.failure(IllegalArgumentException("Research query cannot be empty."))
        }

        return try {
            if (mode == ResearchMode.URL_INSPECT) {
                runUrlInspection(cleanQuery, languageCode)
            } else {
                runGoogleSearchResearch(cleanQuery, mode, languageCode)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Research timed out", e)
            Result.failure(Exception("Research request timed out. Please retry."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Research failed", e)
            Result.failure(e)
        }
    }

    private suspend fun runUrlInspection(
        rawUrl: String,
        languageCode: String
    ): Result<GroundedResearchOutcome> {
        val normalizedUrl = if (rawUrl.startsWith("https://")) rawUrl else "https://$rawUrl"
        val fetched = ModularToolRegistry.fetchPublicHttpsText(normalizedUrl)
        return fetched.fold(
            onSuccess = { (pageTitle, bodyText) ->
                val langDirective = if (languageCode == "bn") "Bengali (বাংলা)" else "English"
                val prompt = buildString {
                    appendLine("Output Language: $langDirective")
                    appendLine("Mode: Live HTTPS Web Page Inspection")
                    appendLine("Source URL: $normalizedUrl")
                    appendLine("Page Title: $pageTitle")
                    appendLine("Extracted Page Content:")
                    appendLine(bodyText)
                    appendLine()
                    appendLine("Analyze ONLY the extracted page text above. Do not fabricate outside claims.")
                }

                val response = executeWithFallback(primaryUrlModel, fallbackUrlModel, prompt)
                val fullText = response.text.orEmpty().trim()
                if (fullText.isBlank()) {
                    return Result.failure(IllegalStateException("Empty analysis returned for URL."))
                }
                val (summary, findings, analysis) = splitSections(fullText)
                Result.success(
                    GroundedResearchOutcome(
                        query = normalizedUrl,
                        mode = ResearchMode.URL_INSPECT,
                        summary = summary,
                        keyFindings = findings,
                        competitorAnalysis = analysis,
                        searchQueriesUsed = listOf("HTTPS Direct Fetch: $normalizedUrl"),
                        verifiedSources = listOf(VerifiedSource(title = pageTitle.take(120), url = normalizedUrl)),
                        groundedWithLiveSearch = true
                    )
                )
            },
            onFailure = { err -> Result.failure(err) }
        )
    }

    private suspend fun runGoogleSearchResearch(
        query: String,
        mode: ResearchMode,
        languageCode: String
    ): Result<GroundedResearchOutcome> {
        val langDirective = if (languageCode == "bn") "Bengali (বাংলা)" else "English"
        val modeFocus = when (mode) {
            ResearchMode.TOPIC -> "Comprehensive topic research with verified background, latest developments, and actionable takeaways."
            ResearchMode.FACT_CHECK -> "Strict fact-checking: verify whether the claim is supported, disputed, or unverified according to current web sources."
            ResearchMode.TRENDS -> "Trend radar: identify current momentum, audience demand, emerging subtopics, and timely angles."
            ResearchMode.COMPETITOR -> "Competitor & content landscape analysis: examine top players, common patterns, content gaps, and differentiation opportunities."
            ResearchMode.URL_INSPECT -> "Web page analysis."
        }

        val prompt = buildString {
            appendLine("Output Language: $langDirective")
            appendLine("Research Mode: ${mode.labelEn} — $modeFocus")
            appendLine("Query / Topic: $query")
            appendLine("Use Google Search grounding to retrieve up-to-date facts. Never fabricate URLs or unverified citations.")
        }

        val response = executeWithFallback(primarySearchModel, fallbackSearchModel, prompt)
        val fullText = response.text.orEmpty().trim()
        if (fullText.isBlank()) {
            return Result.failure(IllegalStateException("Research engine returned an empty report."))
        }

        val grounding = response.candidates.firstOrNull()?.groundingMetadata
        val queriesUsed = grounding?.webSearchQueries.orEmpty().filter { it.isNotBlank() }.distinct()
        val verifiedSources = grounding?.groundingChunks
            .orEmpty()
            .mapNotNull { chunk ->
                val web = chunk.web ?: return@mapNotNull null
                val uri = web.uri?.trim().orEmpty()
                if (uri.isBlank()) return@mapNotNull null
                VerifiedSource(
                    title = web.title?.trim().orEmpty().ifBlank { uri }.take(140),
                    url = uri
                )
            }
            .distinctBy { it.url }

        val (summary, findings, competitor) = splitSections(fullText)
        val honestCompetitor = if (verifiedSources.isEmpty()) {
            val notice = if (languageCode == "bn") {
                "\n\n[সততা নোট] এই প্রশ্নে গুগল সার্চ গ্রাউন্ডিং কোনো সরাসরি ওয়েব লিংক ফেরত দেয়নি; কোনো ভুয়া উৎস যোগ করা হয়নি।"
            } else {
                "\n\n[Honesty Note] Google Search grounding returned 0 direct web source links for this query; no citations were fabricated."
            }
            (competitor + notice).trim()
        } else {
            competitor
        }

        return Result.success(
            GroundedResearchOutcome(
                query = query,
                mode = mode,
                summary = summary,
                keyFindings = findings,
                competitorAnalysis = honestCompetitor,
                searchQueriesUsed = queriesUsed,
                verifiedSources = verifiedSources,
                groundedWithLiveSearch = verifiedSources.isNotEmpty() || queriesUsed.isNotEmpty()
            )
        )
    }

    /**
     * Compact text helper used when the Autonomous Task Planner invokes the `google_search_research` tool.
     */
    suspend fun runCompactToolSearch(query: String, languageCode: String): Result<String> {
        return runResearch(query, ResearchMode.TOPIC, languageCode).map { outcome ->
            val srcNote = if (outcome.verifiedSources.isNotEmpty()) {
                " (${outcome.verifiedSources.size} verified web sources)"
            } else {
                " (no direct web chunks returned)"
            }
            "${outcome.summary}$srcNote"
        }
    }

    private fun splitSections(raw: String): Triple<String, String, String> {
        val summaryIdx = raw.indexOf("[SUMMARY]", ignoreCase = true)
        val findingsIdx = raw.indexOf("[KEY FINDINGS]", ignoreCase = true)
        val compIdx = raw.indexOf("[COMPETITOR", ignoreCase = true)

        if (summaryIdx == -1 && findingsIdx == -1) {
            return Triple(raw.take(900), raw, "")
        }

        val summaryStart = if (summaryIdx >= 0) summaryIdx + "[SUMMARY]".length else 0
        val summaryEnd = when {
            findingsIdx > summaryStart -> findingsIdx
            compIdx > summaryStart -> compIdx
            else -> raw.length
        }
        val summary = raw.substring(summaryStart, summaryEnd).trim()

        val findings = if (findingsIdx >= 0) {
            val start = findingsIdx + "[KEY FINDINGS]".length
            val end = if (compIdx > start) compIdx else raw.length
            raw.substring(start, end).trim()
        } else {
            ""
        }

        val competitor = if (compIdx >= 0) {
            val afterHeader = raw.indexOf(']', compIdx).let { if (it >= 0) it + 1 else compIdx }
            raw.substring(afterHeader).trim()
        } else {
            ""
        }

        return Triple(
            summary.ifBlank { raw.take(600) },
            findings.ifBlank { raw },
            competitor
        )
    }
}
