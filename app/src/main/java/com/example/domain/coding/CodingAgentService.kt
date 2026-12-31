package com.example.domain.coding

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.data.model.CodePlatform
import com.example.data.model.CodeProject
import com.example.data.model.GeneratedCodeFile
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
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "CodingAgentService"
private const val PRIMARY_TIMEOUT_MS = 35_000L
private const val FALLBACK_TIMEOUT_MS = 45_000L

data class GeneratedCodeWorkspace(
    val name: String,
    val summary: String,
    val files: List<GeneratedCodeFile>,
    val testPlan: String
)

data class DebugFixOutcome(
    val rootCauseAnalysis: String,
    val updatedFiles: List<GeneratedCodeFile>,
    val updatedTestPlan: String
)

class CodingAgentService {

    private val codeWorkspaceSchema = Schema.obj(
        properties = mapOf(
            "name" to Schema.string(description = "Short descriptive project title (2-6 words)"),
            "summary" to Schema.string(description = "Concise architecture & implementation summary"),
            "testPlan" to Schema.string(description = "Concrete unit/UI verification steps and edge cases to test"),
            "files" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "path" to Schema.string(description = "Relative file path e.g. index.html, MainActivity.kt, script.py"),
                        "language" to Schema.string(description = "Language identifier e.g. html, css, js, kotlin, python"),
                        "content" to Schema.string(description = "Complete, production-quality, ready-to-run source code")
                    )
                ),
                description = "2 to 4 complete source files implementing the requested project"
            )
        )
    )

    private val debugFixSchema = Schema.obj(
        properties = mapOf(
            "rootCauseAnalysis" to Schema.string(description = "Clear diagnosis of the error and exact fix applied"),
            "updatedTestPlan" to Schema.string(description = "Regression checks verifying the fix"),
            "files" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "path" to Schema.string(description = "Relative file path"),
                        "language" to Schema.string(description = "Language identifier"),
                        "content" to Schema.string(description = "Complete updated source file with bug fixed")
                    )
                ),
                description = "Updated source files with the bug fixed"
            )
        )
    )

    private val codingSystemInstruction: Content = content {
        text(
            """
            You are RC Coding & Development Agent, a senior Android, Web, and Automation software engineer.
            Rules:
            1. Write complete, runnable, clean, secure code — never placeholder TODOs.
            2. For WEB projects: always include a self-contained `index.html` (with embedded or cleanly linked CSS/JS) so it renders immediately in an interactive preview, plus modular `styles.css` or `app.js` if helpful.
            3. For ANDROID projects: write modern Kotlin + Jetpack Compose Material 3 code with ViewModel/StateFlow and unit tests.
            4. For SCRIPT projects: write clean Python/Kotlin/Shell automation scripts with explicit error handling and zero hardcoded secrets.
            5. Never hardcode API keys or credentials. Always provide a concrete verification & test plan.
            """.trimIndent()
        )
    }

    private fun createWorkspaceModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = codingSystemInstruction,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = codeWorkspaceSchema
                maxOutputTokens = 8192
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private fun createDebugModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = codingSystemInstruction,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = debugFixSchema
                maxOutputTokens = 8192
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryWorkspaceModel by lazy { createWorkspaceModel("gemini-4-hydrogen", ThinkingLevel.LOW) }
    private val fallbackWorkspaceModel by lazy { createWorkspaceModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL) }
    private val primaryDebugModel by lazy { createDebugModel("gemini-4-hydrogen", ThinkingLevel.LOW) }
    private val fallbackDebugModel by lazy { createDebugModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL) }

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

    private suspend fun streamJsonWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        prompt: String
    ): String {
        suspend fun runModel(model: GenerativeModel): String {
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            return buffer.toString().trim()
        }

        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { runModel(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary coding model timed out; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(TAG, "Primary coding model hit transient failure; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { runModel(fallback) }
    }

    suspend fun generateProject(
        platform: CodePlatform,
        prompt: String,
        languageCode: String
    ): Result<GeneratedCodeWorkspace> {
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isEmpty()) {
            return Result.failure(IllegalArgumentException("Describe the app, website, or script to build."))
        }
        return try {
            val fullPrompt = buildString {
                appendLine("Target Platform: ${platform.name} (${platform.labelEn})")
                appendLine("Explanation Language: ${if (languageCode == "bn") "Bengali (বাংলা) for summary/testPlan, standard English identifiers in code" else "English"}")
                if (platform == CodePlatform.WEB) {
                    appendLine("IMPORTANT: Make `index.html` fully standalone with inline <style> and <script> so it previews cleanly in an offline sandboxed WebView without external CDN dependencies.")
                }
                appendLine("Build Request: $cleanPrompt")
            }

            val rawJson = streamJsonWithFallback(primaryWorkspaceModel, fallbackWorkspaceModel, fullPrompt)
            if (rawJson.isBlank()) {
                return Result.failure(IllegalStateException("Coding agent returned empty workspace."))
            }

            val obj = JSONObject(rawJson)
            val name = obj.optString("name", cleanPrompt.take(40)).ifBlank { cleanPrompt.take(40) }.take(120)
            val summary = obj.optString("summary", "").ifBlank { "Generated ${platform.labelEn} workspace." }.take(1800)
            val testPlan = obj.optString("testPlan", "").take(2500)
            val files = parseFiles(obj)

            if (files.isEmpty()) {
                return Result.failure(IllegalStateException("Coding agent produced 0 files."))
            }
            Result.success(GeneratedCodeWorkspace(name = name, summary = summary, files = files, testPlan = testPlan))
        } catch (e: TimeoutCancellationException) {
            Result.failure(Exception("Code generation timed out. Try a more focused prompt."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Code generation failed", e)
            Result.failure(e)
        }
    }

    suspend fun debugAndFixProject(
        project: CodeProject,
        errorOrImprovement: String,
        languageCode: String
    ): Result<DebugFixOutcome> {
        val cleanIssue = errorOrImprovement.trim()
        if (cleanIssue.isEmpty()) {
            return Result.failure(IllegalArgumentException("Enter an error log or improvement request."))
        }
        return try {
            val currentFiles = project.parsedFiles()
            val prompt = buildString {
                appendLine("Project: ${project.name} (${project.platform})")
                appendLine("Explanation Language: ${if (languageCode == "bn") "Bengali (বাংলা)" else "English"}")
                appendLine("Error Log / Improvement Request: $cleanIssue")
                appendLine("Existing Files:")
                currentFiles.forEach { file ->
                    appendLine("--- FILE: ${file.path} (${file.language}) ---")
                    appendLine(file.content.take(4000))
                }
                appendLine("Analyze the root cause and return the complete fixed files.")
            }

            val rawJson = streamJsonWithFallback(primaryDebugModel, fallbackDebugModel, prompt)
            if (rawJson.isBlank()) {
                return Result.failure(IllegalStateException("Debugger returned an empty response."))
            }
            val obj = JSONObject(rawJson)
            val analysis = obj.optString("rootCauseAnalysis", "Code updated.").take(1800)
            val testPlan = obj.optString("updatedTestPlan", project.testPlan).take(2500)
            val updatedFiles = parseFiles(obj).ifEmpty { currentFiles }

            Result.success(
                DebugFixOutcome(
                    rootCauseAnalysis = analysis,
                    updatedFiles = updatedFiles,
                    updatedTestPlan = testPlan
                )
            )
        } catch (e: TimeoutCancellationException) {
            Result.failure(Exception("Debug analysis timed out. Please retry."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Code debugging failed", e)
            Result.failure(e)
        }
    }

    private fun parseFiles(obj: JSONObject): List<GeneratedCodeFile> {
        val arr = obj.optJSONArray("files") ?: return emptyList()
        val list = mutableListOf<GeneratedCodeFile>()
        for (i in 0 until arr.length().coerceAtMost(8)) {
            val f = arr.optJSONObject(i) ?: continue
            val path = f.optString("path", "file_${i + 1}.txt").ifBlank { "file_${i + 1}.txt" }
            val language = f.optString("language", "text")
            val content = f.optString("content", "")
            if (content.isNotBlank()) {
                list.add(GeneratedCodeFile(path = path, language = language, content = content))
            }
        }
        return list
    }

    companion object {
        fun exportProjectViaShareSheet(context: Context, project: CodeProject): Boolean {
            val files = project.parsedFiles()
            if (files.isEmpty()) return false
            val bundle = buildString {
                appendLine("=== RC CODING AGENT EXPORT: ${project.name} (${project.platform}) ===")
                appendLine(project.summary)
                appendLine()
                files.forEach { file ->
                    appendLine("========================================")
                    appendLine("FILE: ${file.path}")
                    appendLine("========================================")
                    appendLine(file.content)
                    appendLine()
                }
                if (project.testPlan.isNotBlank()) {
                    appendLine("=== TEST & VERIFICATION PLAN ===")
                    appendLine(project.testPlan)
                }
            }
            return try {
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, "RC Code Export: ${project.name}")
                    putExtra(Intent.EXTRA_TEXT, bundle)
                }
                val chooser = Intent.createChooser(shareIntent, "Export ${project.name}").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(chooser)
                true
            } catch (_: Exception) {
                false
            }
        }
    }
}
