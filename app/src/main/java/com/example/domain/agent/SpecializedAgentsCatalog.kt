package com.example.domain.agent

enum class AgentOperationalState(val labelEn: String, val labelBn: String) {
    OPERATIONAL("LIVE", "সক্রিয়"),
    HYBRID_GATED("HYBRID • GATED", "হাইব্রিড • অনুমোদন"),
    APPROVAL_GATED("APPROVAL GATED", "অনুমোদন সাপেক্ষ")
}

data class SpecializedAgentProfile(
    val id: String,
    val number: Int,
    val nameEn: String,
    val nameBn: String,
    val domain: String,
    val responsibilityEn: String,
    val responsibilityBn: String,
    val assignedTools: List<String>,
    val permissionRequirements: String,
    val operationalState: AgentOperationalState,
    val quickMissionPromptEn: String,
    val quickMissionPromptBn: String
)

object SpecializedAgentsCatalog {

    val allAgents: List<SpecializedAgentProfile> = listOf(
        SpecializedAgentProfile(
            id = "research_agent",
            number = 1,
            nameEn = "Research Agent",
            nameBn = "রিসার্চ এজেন্ট",
            domain = "INTELLIGENCE",
            responsibilityEn = "Runs real Google Search-grounded topic research, fact checks, trend discovery, competitor analysis, and verified source collection.",
            responsibilityBn = "গুগল সার্চ গ্রাউন্ডিং ব্যবহার করে টপিক রিসার্চ, ফ্যাক্ট চেক, ট্রেন্ড ও প্রতিযোগী বিশ্লেষণ করে।",
            assignedTools = listOf("google_search_research", "analyze_and_draft", "save_memory"),
            permissionRequirements = "INTERNET (Install-time) • Zero fabricated citations",
            operationalState = AgentOperationalState.OPERATIONAL,
            quickMissionPromptEn = "Research emerging AI agent frameworks in 2026 and compare their core strengths.",
            quickMissionPromptBn = "২০২৬ সালের শীর্ষ এআই এজেন্ট ফ্রেমওয়ার্কগুলো গবেষণা ও তুলনা করো।"
        ),
        SpecializedAgentProfile(
            id = "web_browsing_agent",
            number = 2,
            nameEn = "Web Browsing Agent",
            nameBn = "ওয়েব ব্রাউজিং এজেন্ট",
            domain = "INTELLIGENCE",
            responsibilityEn = "Inspects live HTTPS web pages via OkHttp reader, extracts structured facts, and opens verified URLs in Android Browser.",
            responsibilityBn = "লাইভ HTTPS ওয়েবপেজ পড়ে তথ্য সংগ্রহ করে এবং নিরাপদে ব্রাউজারে লিংক খোলে।",
            assignedTools = listOf("fetch_web_page", "open_url_browser", "google_search_research"),
            permissionRequirements = "INTERNET • HTTPS-only read access",
            operationalState = AgentOperationalState.OPERATIONAL,
            quickMissionPromptEn = "Search and inspect official Android Jetpack Compose best practices for adaptive UI.",
            quickMissionPromptBn = "অ্যান্ড্রয়েড জেটপ্যাক কম্পোজ অ্যাডাপ্টিভ ইউআই এর গাইডলাইন খুঁজে বের করো।"
        ),
        SpecializedAgentProfile(
            id = "coding_agent",
            number = 3,
            nameEn = "Coding Agent",
            nameBn = "কোডিং এজেন্ট",
            domain = "ENGINEERING",
            responsibilityEn = "Architects Android/Kotlin apps, responsive HTML/CSS/JS websites, debugs stack traces, writes test plans, and previews web builds live.",
            responsibilityBn = "অ্যান্ড্রয়েড অ্যাপ ও ওয়েবসাইটের কোড তৈরি, বাগ ফিক্স, টেস্ট প্ল্যান এবং লাইভ প্রিভিউ দেয়।",
            assignedTools = listOf("generate_code_workspace", "debug_code_error", "export_file_share"),
            permissionRequirements = "Sandboxed WebView preview • No Dynamic Code Loading (Play-safe)",
            operationalState = AgentOperationalState.OPERATIONAL,
            quickMissionPromptEn = "Design a clean Kotlin MVVM repository and unit test checklist for an expense tracker.",
            quickMissionPromptBn = "একটি এক্সপেন্স ট্র্যাকারের জন্য Kotlin MVVM কোড ও টেস্ট প্ল্যান তৈরি করো।"
        ),
        SpecializedAgentProfile(
            id = "android_automation_agent",
            number = 4,
            nameEn = "Android Automation Agent",
            nameBn = "অ্যান্ড্রয়েড অটোমেশন এজেন্ট",
            domain = "AUTOMATION",
            responsibilityEn = "Launches installed Android apps, prepares calendar events and email drafts via real Android Intents, and invokes approved HTTPS webhooks.",
            responsibilityBn = "ইনস্টল করা অ্যাপ চালু করে, ক্যালেন্ডার ও ইমেইল খসড়া তৈরি করে এবং অনুমোদিত ওয়েবভুক চালায়।",
            assignedTools = listOf("launch_android_app", "add_calendar_event", "draft_email_intent", "external_automation"),
            permissionRequirements = "Android Intents • Explicit Approval for external messaging/webhooks",
            operationalState = AgentOperationalState.HYBRID_GATED,
            quickMissionPromptEn = "Organize today's focus schedule and prepare an agenda event in RC Calendar.",
            quickMissionPromptBn = "আজকের ফোকাস রুটিন সাজাও এবং ক্যালেন্ডার ইভেন্ট তৈরি করো।"
        ),
        SpecializedAgentProfile(
            id = "file_management_agent",
            number = 5,
            nameEn = "File Management Agent",
            nameBn = "ফাইল ম্যানেজমেন্ট এজেন্ট",
            domain = "AUTOMATION",
            responsibilityEn = "Packages generated chats, code bundles, thumbnails, and rendered MP4 videos into app-scoped storage, MediaStore Movies, or Share Sheet.",
            responsibilityBn = "চ্যাট, কোড, থাম্বনেইল ও MP4 ভিডিও ফাইল সংরক্ষণ ও শেয়ার করে।",
            assignedTools = listOf("export_file_share", "save_video_mediastore", "delete_file"),
            permissionRequirements = "App-scoped storage & MediaStore • Destructive deletion strictly gated",
            operationalState = AgentOperationalState.HYBRID_GATED,
            quickMissionPromptEn = "Summarize my active workspace deliverables and prepare an export checklist.",
            quickMissionPromptBn = "আমার বর্তমান কাজের তালিকা যাচাই করে এক্সপোর্ট চেকলিস্ট তৈরি করো।"
        ),
        SpecializedAgentProfile(
            id = "content_creation_agent",
            number = 6,
            nameEn = "Content Creation Agent",
            nameBn = "কনটেন্ট ক্রিয়েশন এজেন্ট",
            domain = "STUDIO",
            responsibilityEn = "Transforms research into audience-tailored content concepts, SEO titles, hooks, descriptions, and multi-platform packages.",
            responsibilityBn = "গবেষণা থেকে দর্শক-উপযোগী কনটেন্ট আইডিয়া, টাইটেল, হুক ও বিবরণ তৈরি করে।",
            assignedTools = listOf("analyze_and_draft", "google_search_research"),
            permissionRequirements = "Firebase AI Logic • Cloud sync",
            operationalState = AgentOperationalState.OPERATIONAL,
            quickMissionPromptEn = "Create a 5-video YouTube content roadmap on practical AI productivity for beginners.",
            quickMissionPromptBn = "নতুনদের জন্য এআই প্রোডাক্টিভিটি নিয়ে ৫টি ইউটিউব ভিডিওর রোডম্যাপ তৈরি করো।"
        ),
        SpecializedAgentProfile(
            id = "script_writing_agent",
            number = 7,
            nameEn = "Script Writing Agent",
            nameBn = "স্ক্রিপ্ট রাইটিং এজেন্ট",
            domain = "STUDIO",
            responsibilityEn = "Writes complete paced narration scripts, scene-by-scene storyboards, synchronized subtitles, and visual prompts in English or Bengali.",
            responsibilityBn = "ইংরেজি বা বাংলায় পূর্ণাঙ্গ ভিডিও স্ক্রিপ্ট, সিন-বাই-সিন স্টোরিবোর্ড ও সাবটাইটেল লেখে।",
            assignedTools = listOf("generate_video_script", "analyze_and_draft"),
            permissionRequirements = "Firebase AI Logic (Structured JSON schema)",
            operationalState = AgentOperationalState.OPERATIONAL,
            quickMissionPromptEn = "Write a 60-second engaging YouTube Shorts script explaining how neural networks learn.",
            quickMissionPromptBn = "নিউরাল নেটওয়ার্ক কীভাবে শেখে তা নিয়ে ৬০ সেকেন্ডের ইউটিউব শর্টস স্ক্রিপ্ট লেখো।"
        ),
        SpecializedAgentProfile(
            id = "image_generation_agent",
            number = 8,
            nameEn = "Image Generation Agent",
            nameBn = "ইমেজ জেনারেশন এজেন্ট",
            domain = "STUDIO",
            responsibilityEn = "Generates real high-contrast scene illustrations and YouTube thumbnails in 16:9, 9:16, or 1:1 using Gemini Nano Banana 2.1.",
            responsibilityBn = "Gemini Nano Banana 2.1 দিয়ে 16:9, 9:16 বা 1:1 সিন ভিজ্যুয়াল ও থাম্বনেইল তৈরি করে।",
            assignedTools = listOf("generate_ai_image"),
            permissionRequirements = "Firebase AI Logic Image Model (gemini-nano-banana-2.1)",
            operationalState = AgentOperationalState.OPERATIONAL,
            quickMissionPromptEn = "Draft high-impact thumbnail visual concepts for a tech documentary video.",
            quickMissionPromptBn = "একটি টেক ডকুমেন্টারির জন্য আকর্ষণীয় থাম্বনেইল ভিজ্যুয়াল প্রম্পট তৈরি করো।"
        ),
        SpecializedAgentProfile(
            id = "video_generation_agent",
            number = 9,
            nameEn = "Video Generation Agent",
            nameBn = "ভিডিও জেনারেশন এজেন্ট",
            domain = "STUDIO",
            responsibilityEn = "Orchestrates visual scenes into motion frames on-device and exposes an honest pluggable slot for external cloud video-clip APIs.",
            responsibilityBn = "অন-ডিভাইস মোশন ফ্রেম তৈরি করে এবং ক্লাউড ভিডিও এপিআই সংযোগের মডুলার স্লট পরিচালনা করে।",
            assignedTools = listOf("render_mp4_video", "cloud_video_clip_api"),
            permissionRequirements = "On-device MediaCodec live • External Veo/Runway API requires user key",
            operationalState = AgentOperationalState.HYBRID_GATED,
            quickMissionPromptEn = "Plan a complete 14-stage video production workflow for a 60-second space science short.",
            quickMissionPromptBn = "মহাকাশ বিজ্ঞান নিয়ে ৬০ সেকেন্ডের ভিডিওর ১৪-ধাপের প্রোডাকশন প্ল্যান তৈরি করো।"
        ),
        SpecializedAgentProfile(
            id = "voiceover_agent",
            number = 10,
            nameEn = "Voiceover Agent",
            nameBn = "ভয়েসওভার এজেন্ট",
            domain = "STUDIO",
            responsibilityEn = "Synthesizes real English and Bengali narration WAV audio files via Android TextToSpeech.synthesizeToFile with male/female pitch profiles.",
            responsibilityBn = "Android TTS ইঞ্জিনে ইংরেজি ও বাংলা ন্যারেশন অডিও ফাইল তৈরি করে।",
            assignedTools = listOf("synthesize_voiceover", "read_aloud"),
            permissionRequirements = "Android TTS Service (On-device)",
            operationalState = AgentOperationalState.OPERATIONAL,
            quickMissionPromptEn = "Prepare a crisp spoken morning briefing summarizing my saved memories and tasks.",
            quickMissionPromptBn = "আমার সংরক্ষিত মেমরি ও কাজের সারসংক্ষেপ নিয়ে একটি ভয়েস ব্রিফিং তৈরি করো।"
        ),
        SpecializedAgentProfile(
            id = "video_editing_agent",
            number = 11,
            nameEn = "Video Editing Agent",
            nameBn = "ভিডিও এডিটিং এজেন্ট",
            domain = "STUDIO",
            responsibilityEn = "Assembles AI scene visuals, smooth Ken Burns zoom motion, burned-in subtitles, and voiceover audio into a real H.264/AAC MP4 file via MediaCodec & MediaMuxer.",
            responsibilityBn = "ভিজ্যুয়াল, সাবটাইটেল ও ভয়েসওভার একত্র করে MediaCodec/MediaMuxer দিয়ে আসল MP4 ভিডিও রেন্ডার করে।",
            assignedTools = listOf("render_mp4_video", "save_video_mediastore"),
            permissionRequirements = "On-device Android MediaCodec & MediaMuxer • Zero-permission MediaStore save",
            operationalState = AgentOperationalState.OPERATIONAL,
            quickMissionPromptEn = "Audit video pacing, aspect ratio, and subtitle readability rules for Shorts vs Long-Form.",
            quickMissionPromptBn = "শর্টস ও লং ভিডিওর পেসিং এবং সাবটাইটেল মানদণ্ড যাচাই করো।"
        ),
        SpecializedAgentProfile(
            id = "social_media_agent",
            number = 12,
            nameEn = "Social Media Agent",
            nameBn = "সোশ্যাল মিডিয়া এজেন্ট",
            domain = "DISTRIBUTION",
            responsibilityEn = "Generates optimized titles, captions, hashtags, and opens Android Share Sheet; direct auto-publishing requires OAuth + explicit approval.",
            responsibilityBn = "টাইটেল, ক্যাপশন ও হ্যাশট্যাগ তৈরি করে এবং শেয়ার করে; সরাসরি পাবলিশিংয়ে অনুমোদন লাগে।",
            assignedTools = listOf("analyze_and_draft", "export_file_share", "publish_social_content"),
            permissionRequirements = "Share Sheet live • Direct YouTube/TikTok/FB auto-publish requires OAuth & Approval",
            operationalState = AgentOperationalState.APPROVAL_GATED,
            quickMissionPromptEn = "Generate YouTube SEO title, description, tags, and Reel captions for an AI tutorial.",
            quickMissionPromptBn = "একটি এআই টিউটোরিয়ালের জন্য ইউটিউব টাইটেল, বিবরণ ও রিলস ক্যাপশন লেখো।"
        ),
        SpecializedAgentProfile(
            id = "data_analysis_agent",
            number = 13,
            nameEn = "Data Analysis Agent",
            nameBn = "ডেটা অ্যানালিসিস এজেন্ট",
            domain = "INTELLIGENCE",
            responsibilityEn = "Audits workspace metrics, compares competitor benchmarks, structures tables, and evaluates KPIs without fabricating numbers.",
            responsibilityBn = "ওয়ার্কস্পেস ডেটা, প্রতিযোগী বেঞ্চমার্ক ও সূচক বিশ্লেষণ করে।",
            assignedTools = listOf("summarize_workspace", "analyze_and_draft", "google_search_research"),
            permissionRequirements = "Read-only scoped Firestore + Grounded Search",
            operationalState = AgentOperationalState.OPERATIONAL,
            quickMissionPromptEn = "Analyze my current RC memories, plans, and progress metrics to suggest top priorities.",
            quickMissionPromptBn = "আমার বর্তমান মেমরি ও কাজের অগ্রগতি বিশ্লেষণ করে অগ্রাধিকার তালিকা তৈরি করো।"
        ),
        SpecializedAgentProfile(
            id = "personal_assistant_agent",
            number = 14,
            nameEn = "Personal Assistant Agent",
            nameBn = "পার্সোনাল অ্যাসিস্ট্যান্ট এজেন্ট",
            domain = "CORE",
            responsibilityEn = "Manages bilingual chat, persistent personal memory, daily events, reminders, live weather, and morning/evening briefings.",
            responsibilityBn = "দৈনন্দিন চ্যাট, মেমরি, আজকের ইভেন্ট, রিমাইন্ডার এবং আবহাওয়া পরিচালনা করে।",
            assignedTools = listOf("save_memory", "search_memory", "add_calendar_event", "read_aloud"),
            permissionRequirements = "User-scoped Firestore + Android TTS/STT",
            operationalState = AgentOperationalState.OPERATIONAL,
            quickMissionPromptEn = "Save my core weekly work routine to Personal Memory and build a focus checklist.",
            quickMissionPromptBn = "আমার সাপ্তাহিক কাজের রুটিন মেমরিতে সংরক্ষণ করো এবং ফোকাস চেকলিস্ট বানাও।"
        ),
        SpecializedAgentProfile(
            id = "quality_assurance_agent",
            number = 15,
            nameEn = "Quality Assurance Agent",
            nameBn = "কোয়ালিটি অ্যাসুরেন্স এজেন্ট",
            domain = "VERIFICATION",
            responsibilityEn = "Verifies step outputs, checks video deliverables and citations for completeness, flags missing integrations, and prevents fake success claims.",
            responsibilityBn = "প্রতিটি কাজের ফলাফল, ভিডিও ফাইল ও তথ্যসূত্র যাচাই করে এবং অসম্পূর্ণ কাজ স্পষ্টভাবে রিপোর্ট করে।",
            assignedTools = listOf("verify_deliverable", "summarize_workspace", "analyze_and_draft"),
            permissionRequirements = "Read-only verification & audit logging",
            operationalState = AgentOperationalState.OPERATIONAL,
            quickMissionPromptEn = "Run a quality verification audit across my latest task plans and saved memories.",
            quickMissionPromptBn = "আমার সাম্প্রতিক প্ল্যান ও মেমরিগুলোর মান যাচাই রিপোর্ট তৈরি করো।"
        )
    )

    fun byId(id: String): SpecializedAgentProfile =
        allAgents.firstOrNull { it.id == id } ?: allAgents.first { it.id == "personal_assistant_agent" }

    fun matchAgentForTool(toolName: String): SpecializedAgentProfile {
        val normalized = toolName.trim().lowercase()
        return allAgents.firstOrNull { normalized in it.assignedTools }
            ?: when (normalized) {
                "process_payment", "send_message", "modify_account" -> byId("android_automation_agent")
                "delete_file" -> byId("file_management_agent")
                else -> byId("personal_assistant_agent")
            }
    }
}
