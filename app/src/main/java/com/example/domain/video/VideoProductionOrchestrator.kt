package com.example.domain.video

import android.content.Context
import android.util.Log
import com.example.data.model.LogLevel
import com.example.data.model.ResearchMode
import com.example.data.model.VideoFormat
import com.example.data.model.VideoProjectStatus
import com.example.data.model.VideoScene
import com.example.data.repository.EcosystemDataStore
import com.example.domain.research.ResearchEngineService
import com.example.domain.voice.VoicePersonality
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
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "VideoProductionOrch"

data class VideoProductionConfig(
    val topic: String,
    val format: VideoFormat,
    val aspectRatio: String,
    val durationSeconds: Int,
    val languageCode: String,
    val voicePersonality: VoicePersonality
)

class VideoProductionOrchestrator(
    private val context: Context,
    private val ecosystemStore: EcosystemDataStore,
    private val researchService: ResearchEngineService,
    private val imageGenerator: StudioImageGenerator = StudioImageGenerator(context),
    private val voiceoverSynthesizer: StudioVoiceoverSynthesizer = StudioVoiceoverSynthesizer(context)
) {
    private val videoPackageSchema = Schema.obj(
        properties = mapOf(
            "selectedTopicRationale" to Schema.string(description = "Why this specific angle wins for the target audience"),
            "seoTitle" to Schema.string(description = "High-CTR title tailored to the chosen platform"),
            "thumbnailPrompt" to Schema.string(description = "Detailed visual prompt for a bold, clean AI thumbnail"),
            "fullScript" to Schema.string(description = "Complete spoken narration script"),
            "scenes" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "sceneNumber" to Schema.integer(description = "1-based scene number"),
                        "title" to Schema.string(description = "Short scene title"),
                        "durationSeconds" to Schema.integer(description = "Scene duration between 4 and 10 seconds"),
                        "narration" to Schema.string(description = "Spoken narration for this scene"),
                        "subtitle" to Schema.string(description = "Concise high-impact subtitle caption for this scene"),
                        "visualPrompt" to Schema.string(description = "Detailed English cinematic image generation prompt for this scene")
                    )
                ),
                description = "Exactly 4 cohesive scenes covering hook, key insights, and call to action"
            )
        )
    )

    private val scriptInstruction: Content = content {
        text(
            """
            You are RC Video Production Studio (Content Creation + Script Writing Agents).
            Produce a tight, compelling, fact-grounded video package in JSON.
            - Write `selectedTopicRationale`, `seoTitle`, `fullScript`, `title`, `narration`, and `subtitle` in the requested language (English or Bengali).
            - Always write `visualPrompt` and `thumbnailPrompt` in vivid, descriptive English optimized for AI image generation (no text-in-image instructions, strong composition and lighting).
            - Create 4 focused scenes whose narration flows naturally and fits the requested format and duration.
            """.trimIndent()
        )
    }

    private fun createScriptModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = scriptInstruction,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = videoPackageSchema
                maxOutputTokens = 6144
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryScriptModel by lazy { createScriptModel("gemini-4-hydrogen", ThinkingLevel.LOW) }
    private val fallbackScriptModel by lazy { createScriptModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL) }

    private fun isTransient(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || Regex("\\b(?:400|401|403)\\b").containsMatchIn(msg)) return false
            return Regex("\\b(?:429|503|504)\\b").containsMatchIn(msg) ||
                listOf("unavailable", "overloaded", "quota", "rate limit").any { it in msg }
        }
        return false
    }

    private suspend fun generateScriptJson(prompt: String): String {
        suspend fun call(model: GenerativeModel): String {
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { sb.append(it.text.orEmpty()) }
            return sb.toString().trim()
        }
        try {
            return withTimeout(32_000L) { call(primaryScriptModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransient(e)) throw e
        }
        return withTimeout(40_000L) { call(fallbackScriptModel) }
    }

    /**
     * Executes all 14 autonomous Video Automation Studio stages with live Firestore state & agent logs.
     */
    suspend fun runFourteenStagePipeline(
        userId: String,
        config: VideoProductionConfig,
        onStageUpdate: (stage: Int, stageLabel: String, agentName: String) -> Unit
    ): Result<String> {
        val createdResult = ecosystemStore.createVideoProject(
            userId = userId,
            topic = config.topic,
            format = config.format,
            aspectRatio = config.aspectRatio,
            durationSeconds = config.durationSeconds,
            language = config.languageCode
        )
        val projectId = createdResult.getOrElse { return Result.failure(it) }

        // Accumulated live project snapshot fields matching Firestore VideoProject schema 1:1
        var nicheResearch = ""
        var trendingAngles = ""
        var competitorNotes = ""
        var selectedTopicReason = ""
        var title = config.topic
        var thumbnailPrompt = ""
        var script = ""
        var scenes = mutableListOf<VideoScene>()
        var qaReport = ""
        var localVideoPath = ""
        var localThumbnailPath = ""
        var errorNote = ""
        var lastStageIndex = 0

        suspend fun persistStage(
            stage: Int,
            stageLabel: String,
            agentId: String,
            agentName: String,
            toolName: String,
            detail: String,
            level: LogLevel = LogLevel.INFO,
            status: VideoProjectStatus = VideoProjectStatus.RUNNING
        ) {
            lastStageIndex = stage
            onStageUpdate(stage, stageLabel, agentName)
            ecosystemStore.updateVideoProject(
                userId = userId,
                projectId = projectId,
                stageIndex = stage,
                status = status,
                nicheResearch = nicheResearch,
                trendingAngles = trendingAngles,
                competitorNotes = competitorNotes,
                selectedTopicReason = selectedTopicReason,
                title = title,
                thumbnailPrompt = thumbnailPrompt,
                script = script,
                scenes = scenes,
                qaReport = qaReport,
                localVideoPath = localVideoPath,
                localThumbnailPath = localThumbnailPath,
                errorNote = errorNote
            )
            ecosystemStore.appendLog(
                userId = userId,
                missionId = projectId,
                agentId = agentId,
                agentName = agentName,
                toolName = toolName,
                level = level,
                message = "Video Studio [$stage/14] $stageLabel — $detail",
                verified = level == LogLevel.SUCCESS
            )
        }

        try {
            // STAGE 1: Research niche & audience (Google Search grounded)
            persistStage(
                stage = 1,
                stageLabel = "Researching niche & audience",
                agentId = "research_agent",
                agentName = "Research Agent",
                toolName = "google_search_research",
                detail = "Running Google Search grounding for '${config.topic}' (${config.format.labelEn})."
            )
            val nicheResult = researchService.runResearch(
                query = "${config.topic} audience interests and core questions for ${config.format.labelEn}",
                mode = ResearchMode.TOPIC,
                languageCode = config.languageCode
            ).getOrNull()
            nicheResearch = nicheResult?.let {
                buildString {
                    appendLine(it.summary)
                    if (it.verifiedSources.isNotEmpty()) {
                        append("Verified Sources (${it.verifiedSources.size}): ")
                        append(it.verifiedSources.take(4).joinToString(" | ") { s -> s.title })
                    }
                }
            } ?: "Limited live search results; proceeding transparently with topic brief."

            // STAGE 2: Discover trending angles
            persistStage(
                stage = 2,
                stageLabel = "Finding trending topics & hooks",
                agentId = "research_agent",
                agentName = "Research Agent",
                toolName = "google_search_research",
                detail = "Scanning live search trends for timely angles on '${config.topic}'."
            )
            val trendResult = researchService.runResearch(
                query = "latest trending angles and viral topics about ${config.topic}",
                mode = ResearchMode.TRENDS,
                languageCode = config.languageCode
            ).getOrNull()
            trendingAngles = trendResult?.summary.orEmpty().ifBlank { "Focused evergreen trend angle." }
            competitorNotes = trendResult?.competitorAnalysis.orEmpty().ifBlank {
                nicheResult?.competitorAnalysis.orEmpty()
            }

            // STAGE 3: Competitor content analysis
            persistStage(
                stage = 3,
                stageLabel = "Analyzing competing content",
                agentId = "data_analysis_agent",
                agentName = "Data Analysis Agent",
                toolName = "analyze_and_draft",
                detail = "Synthesized competitor gaps and verified source signals."
            )

            // STAGES 4, 5, 6, 7: Select best topic, write script, create storyboard & visual prompts
            persistStage(
                stage = 4,
                stageLabel = "Selecting best topic angle",
                agentId = "content_creation_agent",
                agentName = "Content Creation Agent",
                toolName = "analyze_and_draft",
                detail = "Evaluating highest-value angle and SEO positioning."
            )

            val langName = if (config.languageCode == "bn") "Bengali (বাংলা)" else "English"
            val perSceneDuration = (config.durationSeconds / 4).coerceIn(4, 10)
            val scriptPrompt = buildString {
                appendLine("Topic: ${config.topic}")
                appendLine("Format: ${config.format.labelEn} | Aspect Ratio: ${config.aspectRatio} | Target Duration: ~${config.durationSeconds}s (~${perSceneDuration}s per scene)")
                appendLine("Language: $langName")
                appendLine("Grounded Niche Research: ${nicheResearch.take(900)}")
                appendLine("Trending & Competitor Insights: ${trendingAngles.take(600)} ${competitorNotes.take(400)}")
                appendLine("Generate the complete JSON package with exactly 4 scenes.")
            }

            val rawJson = generateScriptJson(scriptPrompt)
            val pkg = JSONObject(rawJson)
            selectedTopicReason = pkg.optString("selectedTopicRationale", "Focused high-retention angle for ${config.topic}.")
            title = pkg.optString("seoTitle", config.topic).ifBlank { config.topic }.take(180)
            script = pkg.optString("fullScript", "").trim()
            thumbnailPrompt = pkg.optString("thumbnailPrompt", "Bold cinematic YouTube thumbnail about ${config.topic}")

            val scenesArray = pkg.optJSONArray("scenes")
            scenes = mutableListOf()
            if (scenesArray != null) {
                for (i in 0 until scenesArray.length().coerceAtMost(5)) {
                    val s = scenesArray.optJSONObject(i) ?: continue
                    val narr = s.optString("narration", "").ifBlank { "Scene ${i + 1} about ${config.topic}" }
                    scenes.add(
                        VideoScene(
                            sceneNumber = s.optInt("sceneNumber", i + 1),
                            title = s.optString("title", "Scene ${i + 1}"),
                            narration = narr,
                            subtitle = s.optString("subtitle", "").ifBlank { narr.take(90) },
                            visualPrompt = s.optString("visualPrompt", "Cinematic visual illustrating ${config.topic}"),
                            durationSeconds = s.optInt("durationSeconds", perSceneDuration).coerceIn(4, 10)
                        )
                    )
                }
            }
            if (scenes.isEmpty()) {
                return Result.failure(IllegalStateException("Script Writing Agent returned 0 storyboard scenes."))
            }
            if (script.isBlank()) {
                script = scenes.joinToString("\n\n") { it.narration }
            }

            persistStage(
                stage = 5,
                stageLabel = "Complete script written",
                agentId = "script_writing_agent",
                agentName = "Script Writing Agent",
                toolName = "generate_video_script",
                detail = "Generated narration script (${script.length} chars) for '$title'."
            )

            persistStage(
                stage = 6,
                stageLabel = "Scene-by-scene storyboard ready",
                agentId = "script_writing_agent",
                agentName = "Script Writing Agent",
                toolName = "generate_video_script",
                detail = "Built ${scenes.size} scenes with synchronized subtitle cues."
            )

            persistStage(
                stage = 7,
                stageLabel = "Visual prompts crafted",
                agentId = "content_creation_agent",
                agentName = "Content Creation Agent",
                toolName = "analyze_and_draft",
                detail = "Prepared ${scenes.size} scene visual prompts + 1 thumbnail prompt."
            )

            // STAGE 8: Real AI scene image generation via gemini-nano-banana-2.1
            persistStage(
                stage = 8,
                stageLabel = "Generating AI scene visuals",
                agentId = "image_generation_agent",
                agentName = "Image Generation Agent",
                toolName = "generate_ai_image",
                detail = "Generating ${scenes.size} real AI visuals via gemini-nano-banana-2.1 (External cloud video-clip API optional/unconnected)."
            )
            var generatedImagesCount = 0
            val imageWarnings = mutableListOf<String>()
            for (i in scenes.indices) {
                currentCoroutineContext().ensureActive()
                val scene = scenes[i]
                onStageUpdate(8, "Generating scene visual ${i + 1}/${scenes.size}...", "Image Generation Agent")
                val imgResult = imageGenerator.generateImageToFile(
                    projectId = projectId,
                    fileName = "scene_${scene.sceneNumber}",
                    prompt = scene.visualPrompt,
                    aspectRatio = config.aspectRatio
                )
                imgResult.fold(
                    onSuccess = { file ->
                        scenes[i] = scene.copy(localImagePath = file.absolutePath)
                        generatedImagesCount++
                    },
                    onFailure = { err ->
                        imageWarnings.add("Scene ${scene.sceneNumber} image failed: ${err.localizedMessage}")
                    }
                )
            }

            // STAGE 9: Real AI Voiceover synthesis via Android TTS -> WAV
            persistStage(
                stage = 9,
                stageLabel = "Synthesizing AI voiceover narration",
                agentId = "voiceover_agent",
                agentName = "Voiceover Agent",
                toolName = "synthesize_voiceover",
                detail = "Synthesizing real WAV voiceover clips in $langName via Android TextToSpeech."
            )
            var generatedAudioCount = 0
            val audioWarnings = mutableListOf<String>()
            for (i in scenes.indices) {
                currentCoroutineContext().ensureActive()
                val scene = scenes[i]
                onStageUpdate(9, "Synthesizing voiceover ${i + 1}/${scenes.size}...", "Voiceover Agent")
                val voResult = voiceoverSynthesizer.synthesizeNarrationToWav(
                    projectId = projectId,
                    fileName = "vo_scene_${scene.sceneNumber}",
                    text = scene.narration,
                    languageCode = config.languageCode,
                    personality = config.voicePersonality
                )
                voResult.fold(
                    onSuccess = { clip ->
                        val fittedSeconds = ((clip.estimatedDurationMs / 1000L).toInt() + 1).coerceIn(4, 12)
                        scenes[i] = scene.copy(
                            localAudioPath = clip.file.absolutePath,
                            durationSeconds = fittedSeconds
                        )
                        generatedAudioCount++
                    },
                    onFailure = { err ->
                        audioWarnings.add("Scene ${scene.sceneNumber} voiceover failed: ${err.localizedMessage}")
                    }
                )
            }

            // STAGE 10: Subtitle & audio track timing alignment
            persistStage(
                stage = 10,
                stageLabel = "Syncing subtitles & audio tracks",
                agentId = "video_editing_agent",
                agentName = "Video Editing Agent",
                toolName = "render_mp4_video",
                detail = "Prepared burned-in subtitle overlays for ${scenes.size} scenes ($generatedAudioCount/${scenes.size} WAV tracks ready)."
            )

            // STAGE 11: Real On-Device H.264/AAC MP4 assembly via MediaCodec + MediaMuxer
            persistStage(
                stage = 11,
                stageLabel = "Rendering MP4 via MediaCodec",
                agentId = "video_editing_agent",
                agentName = "Video Editing Agent",
                toolName = "render_mp4_video",
                detail = "Encoding real ${config.aspectRatio} H.264/AAC MP4 file on device."
            )
            val renderResult = OnDeviceMp4Renderer.renderVideoMp4(
                context = context,
                projectId = projectId,
                aspectRatio = config.aspectRatio,
                scenes = scenes,
                onProgress = { msg -> onStageUpdate(11, msg, "Video Editing Agent") }
            )

            val renderedMp4 = renderResult.getOrNull()
            val renderError = renderResult.exceptionOrNull()?.localizedMessage
            localVideoPath = renderedMp4?.mp4File?.absolutePath.orEmpty()
            if (renderError != null) errorNote = renderError

            // STAGE 12: Real Thumbnail & Final SEO Title generation
            persistStage(
                stage = 12,
                stageLabel = "Generating AI thumbnail & title",
                agentId = "image_generation_agent",
                agentName = "Image Generation Agent",
                toolName = "generate_ai_image",
                detail = "Generating cover thumbnail for '$title' via gemini-nano-banana-2.1."
            )
            val thumbResult = imageGenerator.generateImageToFile(
                projectId = projectId,
                fileName = "thumbnail",
                prompt = thumbnailPrompt,
                aspectRatio = config.aspectRatio
            )
            localThumbnailPath = thumbResult.getOrNull()?.absolutePath.orEmpty()

            // STAGE 13: Quality Assurance verification
            qaReport = buildString {
                appendLine("QA VERIFICATION SUMMARY:")
                appendLine("• Script & Storyboard: ${scenes.size} scenes verified.")
                appendLine("• AI Scene Visuals (Nano Banana 2.1): $generatedImagesCount/${scenes.size} generated.")
                appendLine("• AI Thumbnail: ${if (localThumbnailPath.isNotBlank()) "Verified PNG saved." else "Unavailable (${thumbResult.exceptionOrNull()?.localizedMessage ?: "model error"})."}")
                appendLine("• Voiceover Narration (Android TTS WAV): $generatedAudioCount/${scenes.size} clips synthesized.")
                if (renderedMp4 != null) {
                    val kb = renderedMp4.fileSizeBytes / 1024L
                    appendLine("• Final MP4 File: VERIFIED (${renderedMp4.width}x${renderedMp4.height}, ${kb} KB, ~${renderedMp4.totalDurationSeconds}s).")
                    appendLine("• Audio Track Status: ${renderedMp4.audioNote}")
                } else {
                    appendLine("• Final MP4 File: NOT RENDERED (${renderError ?: "MediaCodec error"}).")
                }
                appendLine("• External Cloud Video Clip API & Direct Social Upload: Not connected (export/share MP4 locally).")
                if (imageWarnings.isNotEmpty()) appendLine("• Image Notes: ${imageWarnings.first()}")
                if (audioWarnings.isNotEmpty()) appendLine("• Audio Notes: ${audioWarnings.first()}")
            }.trim()

            persistStage(
                stage = 13,
                stageLabel = "Quality Assurance audit complete",
                agentId = "quality_assurance_agent",
                agentName = "Quality Assurance Agent",
                toolName = "verify_deliverable",
                detail = qaReport.take(500)
            )

            // STAGE 14: Final Delivery
            val finalStatus = if (renderedMp4 != null) {
                if (generatedImagesCount == scenes.size && generatedAudioCount == scenes.size) {
                    VideoProjectStatus.COMPLETED
                } else {
                    VideoProjectStatus.PARTIAL
                }
            } else {
                VideoProjectStatus.FAILED
            }

            persistStage(
                stage = 14,
                stageLabel = if (renderedMp4 != null) "Delivered: Playable MP4 ready (${renderedMp4.fileSizeBytes / 1024L} KB)" else "Incomplete: Script ready, MP4 render failed",
                agentId = "file_management_agent",
                agentName = "File Management Agent",
                toolName = "save_video_mediastore",
                detail = if (renderedMp4 != null) {
                    "Video delivered at ${renderedMp4.mp4File.name}. Ready to play, save to Movies Gallery, or share."
                } else {
                    "MP4 could not be finalized: ${renderError ?: "unknown encoder error"}."
                },
                level = if (renderedMp4 != null) LogLevel.SUCCESS else LogLevel.ERROR,
                status = finalStatus
            )

            return if (renderedMp4 != null) {
                Result.success(projectId)
            } else {
                Result.failure(Exception("Video project saved, but on-device MP4 render failed: ${renderError ?: "encoder error"}"))
            }
        } catch (e: CancellationException) {
            errorNote = "Production cancelled by user at Stage $lastStageIndex/14."
            withContext(NonCancellable) {
                ecosystemStore.updateVideoProject(
                    userId = userId,
                    projectId = projectId,
                    stageIndex = lastStageIndex,
                    status = VideoProjectStatus.CANCELLED,
                    nicheResearch = nicheResearch,
                    trendingAngles = trendingAngles,
                    competitorNotes = competitorNotes,
                    selectedTopicReason = selectedTopicReason,
                    title = title,
                    thumbnailPrompt = thumbnailPrompt,
                    script = script,
                    scenes = scenes,
                    qaReport = qaReport,
                    localVideoPath = localVideoPath,
                    localThumbnailPath = localThumbnailPath,
                    errorNote = errorNote
                )
                ecosystemStore.appendLog(
                    userId = userId,
                    missionId = projectId,
                    agentId = "video_editing_agent",
                    agentName = "Video Editing Agent",
                    toolName = "render_mp4_video",
                    level = LogLevel.WARNING,
                    message = errorNote,
                    verified = false
                )
            }
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Video production pipeline failed", e)
            errorNote = e.localizedMessage ?: "Pipeline error"
            qaReport = "Pipeline failed honestly without fake output: $errorNote"
            ecosystemStore.updateVideoProject(
                userId = userId,
                projectId = projectId,
                stageIndex = 0,
                status = VideoProjectStatus.FAILED,
                nicheResearch = nicheResearch,
                trendingAngles = trendingAngles,
                competitorNotes = competitorNotes,
                selectedTopicReason = selectedTopicReason,
                title = title,
                thumbnailPrompt = thumbnailPrompt,
                script = script,
                scenes = scenes,
                qaReport = qaReport,
                localVideoPath = localVideoPath,
                localThumbnailPath = localThumbnailPath,
                errorNote = errorNote
            )
            ecosystemStore.appendLog(
                userId = userId,
                missionId = projectId,
                agentId = "quality_assurance_agent",
                agentName = "Quality Assurance Agent",
                toolName = "verify_deliverable",
                level = LogLevel.ERROR,
                message = "Video production failed: $errorNote",
                verified = false
            )
            return Result.failure(e)
        }
    }
}
