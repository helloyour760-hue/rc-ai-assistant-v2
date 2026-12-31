package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class LogLevel {
    INFO, SUCCESS, RETRY, WARNING, ERROR, APPROVAL;

    companion object {
        fun safeValueOf(raw: String?): LogLevel =
            entries.firstOrNull { it.name == raw } ?: INFO
    }
}

enum class VideoFormat(
    val labelEn: String,
    val labelBn: String,
    val defaultAspectRatio: String,
    val defaultDurationSeconds: Int
) {
    YOUTUBE_LONG("YouTube Long-Form", "ইউটিউব লং ভিডিও", "16:9", 60),
    YOUTUBE_SHORTS("YouTube Shorts", "ইউটিউব শর্টস", "9:16", 30),
    FACEBOOK_REELS("Facebook Reels", "ফেসবুক রিলস", "9:16", 30),
    TIKTOK("TikTok Video", "টিকটক ভিডিও", "9:16", 30),
    DOCUMENTARY("Educational Documentary", "শিক্ষামূলক ডকুমেন্টারি", "16:9", 90),
    STORYTELLING("Storytelling Video", "গল্পভিত্তিক ভিডিও", "16:9", 60);

    companion object {
        fun safeValueOf(raw: String?): VideoFormat =
            entries.firstOrNull { it.name == raw } ?: YOUTUBE_LONG
    }
}

enum class VideoProjectStatus {
    DRAFT, RUNNING, COMPLETED, PARTIAL, FAILED, CANCELLED;

    companion object {
        fun safeValueOf(raw: String?): VideoProjectStatus =
            entries.firstOrNull { it.name == raw } ?: DRAFT
    }
}

enum class ResearchMode(val labelEn: String, val labelBn: String) {
    TOPIC("Topic Research", "টপিক রিসার্চ"),
    FACT_CHECK("Fact Check", "ফ্যাক্ট চেক"),
    TRENDS("Trend Radar", "ট্রেন্ড বিশ্লেষণ"),
    COMPETITOR("Competitor Analysis", "প্রতিযোগী বিশ্লেষণ"),
    URL_INSPECT("Web Page Inspect", "ওয়েবপেজ বিশ্লেষণ");

    companion object {
        fun safeValueOf(raw: String?): ResearchMode =
            entries.firstOrNull { it.name == raw } ?: TOPIC
    }
}

enum class CodePlatform(val labelEn: String, val labelBn: String) {
    ANDROID("Android (Kotlin/Compose)", "অ্যান্ড্রয়েড (Kotlin)"),
    WEB("Website (HTML/CSS/JS)", "ওয়েবসাইট (HTML/CSS/JS)"),
    SCRIPT("Automation / Script", "অটোমেশন স্ক্রিপ্ট");

    companion object {
        fun safeValueOf(raw: String?): CodePlatform =
            entries.firstOrNull { it.name == raw } ?: ANDROID
    }
}

@Keep
@IgnoreExtraProperties
data class ExecutionLog(
    @DocumentId val id: String = "",
    val missionId: String = "",
    val agentId: String = "central_orchestrator",
    val agentName: String = "Central AI Brain",
    val toolName: String = "",
    val level: String = LogLevel.INFO.name,
    val message: String = "",
    val verified: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class VideoScene(
    val sceneNumber: Int = 1,
    val title: String = "",
    val narration: String = "",
    val subtitle: String = "",
    val visualPrompt: String = "",
    val durationSeconds: Int = 6,
    val localImagePath: String = "",
    val localAudioPath: String = ""
) {
    fun toMap(): Map<String, Any> = mapOf(
        "sceneNumber" to sceneNumber,
        "title" to title.take(120),
        "narration" to narration.take(1200),
        "subtitle" to subtitle.take(240),
        "visualPrompt" to visualPrompt.take(600),
        "durationSeconds" to durationSeconds.coerceIn(3, 60),
        "localImagePath" to localImagePath.take(400),
        "localAudioPath" to localAudioPath.take(400)
    )

    companion object {
        fun fromMap(map: Map<*, *>): VideoScene = VideoScene(
            sceneNumber = (map["sceneNumber"] as? Number)?.toInt() ?: 1,
            title = (map["title"] as? String).orEmpty(),
            narration = (map["narration"] as? String).orEmpty(),
            subtitle = (map["subtitle"] as? String).orEmpty(),
            visualPrompt = (map["visualPrompt"] as? String).orEmpty(),
            durationSeconds = (map["durationSeconds"] as? Number)?.toInt() ?: 6,
            localImagePath = (map["localImagePath"] as? String).orEmpty(),
            localAudioPath = (map["localAudioPath"] as? String).orEmpty()
        )
    }
}

@Keep
@IgnoreExtraProperties
data class VideoProject(
    @DocumentId val id: String = "",
    val topic: String = "",
    val format: String = VideoFormat.YOUTUBE_LONG.name,
    val aspectRatio: String = "16:9",
    val durationSeconds: Int = 60,
    val language: String = "en",
    val stageIndex: Int = 0,
    val status: String = VideoProjectStatus.DRAFT.name,
    val nicheResearch: String = "",
    val trendingAngles: String = "",
    val competitorNotes: String = "",
    val selectedTopicReason: String = "",
    val title: String = "",
    val thumbnailPrompt: String = "",
    val script: String = "",
    val scenes: List<Map<String, Any>> = emptyList(),
    val qaReport: String = "",
    val localVideoPath: String = "",
    val localThumbnailPath: String = "",
    val errorNote: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun parsedScenes(): List<VideoScene> =
        scenes.map { VideoScene.fromMap(it) }.sortedBy { it.sceneNumber }
}

data class VerifiedSource(
    val title: String = "",
    val url: String = ""
) {
    fun toMap(): Map<String, Any> = mapOf(
        "title" to title.take(180),
        "url" to url.take(600)
    )

    companion object {
        fun fromMap(map: Map<*, *>): VerifiedSource = VerifiedSource(
            title = (map["title"] as? String).orEmpty(),
            url = (map["url"] as? String).orEmpty()
        )
    }
}

@Keep
@IgnoreExtraProperties
data class ResearchReport(
    @DocumentId val id: String = "",
    val query: String = "",
    val mode: String = ResearchMode.TOPIC.name,
    val language: String = "en",
    val summary: String = "",
    val keyFindings: String = "",
    val competitorAnalysis: String = "",
    val searchQueries: List<String> = emptyList(),
    val sources: List<Map<String, Any>> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun parsedSources(): List<VerifiedSource> =
        sources.map { VerifiedSource.fromMap(it) }.filter { it.url.isNotBlank() }
}

data class GeneratedCodeFile(
    val path: String = "",
    val language: String = "text",
    val content: String = ""
) {
    fun toMap(): Map<String, Any> = mapOf(
        "path" to path.take(160),
        "language" to language.take(40),
        "content" to content.take(12000)
    )

    companion object {
        fun fromMap(map: Map<*, *>): GeneratedCodeFile = GeneratedCodeFile(
            path = (map["path"] as? String).orEmpty(),
            language = (map["language"] as? String).orEmpty(),
            content = (map["content"] as? String).orEmpty()
        )
    }
}

@Keep
@IgnoreExtraProperties
data class CodeProject(
    @DocumentId val id: String = "",
    val name: String = "",
    val platform: String = CodePlatform.ANDROID.name,
    val prompt: String = "",
    val summary: String = "",
    val files: List<Map<String, Any>> = emptyList(),
    val testPlan: String = "",
    val debugNotes: String = "",
    val status: String = "READY",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun parsedFiles(): List<GeneratedCodeFile> =
        files.map { GeneratedCodeFile.fromMap(it) }
}

@Keep
@IgnoreExtraProperties
data class CustomToolSpec(
    @DocumentId val id: String = "",
    val name: String = "",
    val displayName: String = "",
    val description: String = "",
    val endpointUrl: String = "",
    val httpMethod: String = "POST",
    val inputSchemaJson: String = "{}",
    val outputSchemaJson: String = "{}",
    val permissionNote: String = "Requires explicit human approval before calling external HTTPS endpoint.",
    val requiresApproval: Boolean = true,
    val enabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
