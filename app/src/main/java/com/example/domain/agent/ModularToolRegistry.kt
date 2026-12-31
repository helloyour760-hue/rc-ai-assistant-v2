package com.example.domain.agent

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.data.model.ApprovalCategory
import com.example.data.model.CustomToolSpec
import com.example.data.model.RiskLevel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.URI
import java.util.concurrent.TimeUnit

enum class ToolOperationalStatus(val labelEn: String, val labelBn: String) {
    LIVE_CLOUD("LIVE • CLOUD", "সক্রিয় • ক্লাউড"),
    LIVE_ON_DEVICE("LIVE • ON-DEVICE", "সক্রিয় • ডিভাইস"),
    CUSTOM_WEBHOOK("CUSTOM • HTTPS", "কাস্টম • HTTPS"),
    NOT_CONNECTED("NOT CONNECTED", "অসংযুক্ত")
}

data class ModularToolSpec(
    val name: String,
    val displayNameEn: String,
    val displayNameBn: String,
    val description: String,
    val inputSchemaJson: String,
    val outputSchemaJson: String,
    val permissionRequirements: String,
    val category: ApprovalCategory,
    val riskLevel: RiskLevel,
    val requiresApproval: Boolean,
    val operationalStatus: ToolOperationalStatus,
    val isCustom: Boolean = false,
    val customToolId: String? = null,
    val endpointUrl: String? = null,
    val httpMethod: String? = null
)

object ModularToolRegistry {

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(18, TimeUnit.SECONDS)
            .followRedirects(false)
            .followSslRedirects(false)
            .build()
    }

    val builtInTools: List<ModularToolSpec> = listOf(
        ModularToolSpec(
            name = "google_search_research",
            displayNameEn = "Google Search Grounding Engine",
            displayNameBn = "গুগল সার্চ রিসার্চ ইঞ্জিন",
            description = "Queries live web information through Firebase AI Logic Google Search grounding and returns verified source URLs.",
            inputSchemaJson = """{"query":"string","mode":"TOPIC|FACT_CHECK|TRENDS|COMPETITOR","language":"en|bn"}""",
            outputSchemaJson = """{"summary":"string","keyFindings":"string","sources":[{"title":"string","url":"string"}]}""",
            permissionRequirements = "INTERNET (Install-time)",
            category = ApprovalCategory.AUTOMATION,
            riskLevel = RiskLevel.LOW,
            requiresApproval = false,
            operationalStatus = ToolOperationalStatus.LIVE_CLOUD
        ),
        ModularToolSpec(
            name = "fetch_web_page",
            displayNameEn = "HTTPS Web Page Reader",
            displayNameBn = "HTTPS ওয়েবপেজ রিডার",
            description = "Fetches a public HTTPS page via OkHttp, strips markup, and extracts readable text for grounded analysis.",
            inputSchemaJson = """{"url":"https://..."}""",
            outputSchemaJson = """{"statusCode":"int","title":"string","excerpt":"string"}""",
            permissionRequirements = "INTERNET • Public HTTPS URLs only",
            category = ApprovalCategory.AUTOMATION,
            riskLevel = RiskLevel.LOW,
            requiresApproval = false,
            operationalStatus = ToolOperationalStatus.LIVE_CLOUD
        ),
        ModularToolSpec(
            name = "open_url_browser",
            displayNameEn = "Android Browser Launcher",
            displayNameBn = "ব্রাউজার লঞ্চার",
            description = "Opens verified HTTPS URLs safely in the user's default Android browser.",
            inputSchemaJson = """{"url":"https://..."}""",
            outputSchemaJson = """{"launched":"boolean"}""",
            permissionRequirements = "Standard Android VIEW Intent",
            category = ApprovalCategory.AUTOMATION,
            riskLevel = RiskLevel.LOW,
            requiresApproval = false,
            operationalStatus = ToolOperationalStatus.LIVE_ON_DEVICE
        ),
        ModularToolSpec(
            name = "analyze_and_draft",
            displayNameEn = "Gemini Multi-Agent Reasoning",
            displayNameBn = "জেমিনি এআই বিশ্লেষণ",
            description = "Runs structured analysis, planning, copywriting, and verification via Gemini 4 Hydrogen with Flash-Lite failover.",
            inputSchemaJson = """{"goal":"string","instruction":"string","language":"en|bn"}""",
            outputSchemaJson = """{"result":"string","verified":"boolean"}""",
            permissionRequirements = "Firebase AI Logic + App Check",
            category = ApprovalCategory.AUTOMATION,
            riskLevel = RiskLevel.LOW,
            requiresApproval = false,
            operationalStatus = ToolOperationalStatus.LIVE_CLOUD
        ),
        ModularToolSpec(
            name = "generate_ai_image",
            displayNameEn = "Gemini Image & Thumbnail Studio",
            displayNameBn = "এআই ইমেজ ও থাম্বনেইল স্টুডিও",
            description = "Generates real scene illustrations and YouTube thumbnails in 16:9, 9:16, or 1:1 via gemini-nano-banana-2.1.",
            inputSchemaJson = """{"prompt":"string","aspectRatio":"16:9|9:16|1:1"}""",
            outputSchemaJson = """{"localImagePath":"string","width":"int","height":"int"}""",
            permissionRequirements = "Firebase AI Logic (Blaze plan for image models)",
            category = ApprovalCategory.AUTOMATION,
            riskLevel = RiskLevel.LOW,
            requiresApproval = false,
            operationalStatus = ToolOperationalStatus.LIVE_CLOUD
        ),
        ModularToolSpec(
            name = "synthesize_voiceover",
            displayNameEn = "Android TTS Audio Synthesizer",
            displayNameBn = "অ্যান্ড্রয়েড ভয়েসওভার সিন্থেসাইজার",
            description = "Synthesizes real WAV narration tracks in English or Bengali using Android TextToSpeech.synthesizeToFile.",
            inputSchemaJson = """{"text":"string","language":"en|bn","voice":"MALE|FEMALE"}""",
            outputSchemaJson = """{"localAudioPath":"string","durationMs":"long"}""",
            permissionRequirements = "Android TTS Engine (On-device)",
            category = ApprovalCategory.AUTOMATION,
            riskLevel = RiskLevel.LOW,
            requiresApproval = false,
            operationalStatus = ToolOperationalStatus.LIVE_ON_DEVICE
        ),
        ModularToolSpec(
            name = "render_mp4_video",
            displayNameEn = "On-Device H.264/AAC MP4 Renderer",
            displayNameBn = "অন-ডিভাইস MP4 ভিডিও রেন্ডারার",
            description = "Encodes scene visuals, Ken Burns motion, burned-in subtitles, and narration audio into a real playable MP4 via MediaCodec & MediaMuxer.",
            inputSchemaJson = """{"scenes":"VideoScene[]","aspectRatio":"16:9|9:16|1:1"}""",
            outputSchemaJson = """{"mp4Path":"string","sizeBytes":"long","verified":"boolean"}""",
            permissionRequirements = "Android MediaCodec & MediaMuxer (App-scoped storage)",
            category = ApprovalCategory.FILE_SYSTEM,
            riskLevel = RiskLevel.LOW,
            requiresApproval = false,
            operationalStatus = ToolOperationalStatus.LIVE_ON_DEVICE
        ),
        ModularToolSpec(
            name = "save_video_mediastore",
            displayNameEn = "Save Video to Movies Gallery",
            displayNameBn = "গ্যালারিতে ভিডিও সংরক্ষণ",
            description = "Exports rendered MP4 videos into Android Movies/RC Studio using zero-permission MediaStore APIs.",
            inputSchemaJson = """{"localVideoPath":"string","displayName":"string"}""",
            outputSchemaJson = """{"contentUri":"string"}""",
            permissionRequirements = "Zero-permission MediaStore (Android 10+)",
            category = ApprovalCategory.FILE_SYSTEM,
            riskLevel = RiskLevel.LOW,
            requiresApproval = false,
            operationalStatus = ToolOperationalStatus.LIVE_ON_DEVICE
        ),
        ModularToolSpec(
            name = "generate_code_workspace",
            displayNameEn = "Coding & App Builder Engine",
            displayNameBn = "কোডিং ও অ্যাপ বিল্ডার",
            description = "Generates structured multi-file Android/Kotlin or HTML/CSS/JS workspaces with test plans and live WebView preview.",
            inputSchemaJson = """{"platform":"ANDROID|WEB|SCRIPT","prompt":"string"}""",
            outputSchemaJson = """{"projectName":"string","files":"CodeFile[]","testPlan":"string"}""",
            permissionRequirements = "Sandboxed WebView preview (No Dynamic Code Loading)",
            category = ApprovalCategory.AUTOMATION,
            riskLevel = RiskLevel.LOW,
            requiresApproval = false,
            operationalStatus = ToolOperationalStatus.LIVE_CLOUD
        ),
        ModularToolSpec(
            name = "launch_android_app",
            displayNameEn = "Android App Launcher",
            displayNameBn = "অ্যান্ড্রয়েড অ্যাপ লঞ্চার",
            description = "Launches installed Android apps (YouTube, Calculator, Calendar, Clock, Notes, Browser, Settings) via safe explicit intents.",
            inputSchemaJson = """{"command":"open youtube|calculator|calendar|clock|notes|browser|settings"}""",
            outputSchemaJson = """{"launched":"boolean","message":"string"}""",
            permissionRequirements = "Manifest <queries> package visibility",
            category = ApprovalCategory.AUTOMATION,
            riskLevel = RiskLevel.LOW,
            requiresApproval = false,
            operationalStatus = ToolOperationalStatus.LIVE_ON_DEVICE
        ),
        ModularToolSpec(
            name = "add_calendar_event",
            displayNameEn = "RC Schedule & Calendar Tool",
            displayNameBn = "ক্যালেন্ডার ইভেন্ট টুল",
            description = "Creates synced events inside RC Today's Events and optionally opens Android Calendar.",
            inputSchemaJson = """{"title":"string","timeLabel":"string","notes":"string"}""",
            outputSchemaJson = """{"eventId":"string"}""",
            permissionRequirements = "User-scoped Firestore + Calendar Intent",
            category = ApprovalCategory.AUTOMATION,
            riskLevel = RiskLevel.LOW,
            requiresApproval = false,
            operationalStatus = ToolOperationalStatus.LIVE_CLOUD
        ),
        ModularToolSpec(
            name = "draft_email_intent",
            displayNameEn = "Email Draft Composer",
            displayNameBn = "ইমেইল খসড়া কম্পোজার",
            description = "Opens the device's mail app with pre-filled subject and body for explicit human review before sending.",
            inputSchemaJson = """{"to":"string","subject":"string","body":"string"}""",
            outputSchemaJson = """{"composerOpened":"boolean"}""",
            permissionRequirements = "Explicit Approval + ACTION_SENDTO mailto Intent",
            category = ApprovalCategory.MESSAGING,
            riskLevel = RiskLevel.MEDIUM,
            requiresApproval = true,
            operationalStatus = ToolOperationalStatus.LIVE_ON_DEVICE
        ),
        ModularToolSpec(
            name = "save_memory",
            displayNameEn = "Save Personal Memory",
            displayNameBn = "মেমরি সংরক্ষণ",
            description = "Persists user preferences, ongoing projects, workflows, and key decisions in encrypted Firestore memory.",
            inputSchemaJson = """{"title":"string","content":"string","category":"MEMORY_CATEGORY"}""",
            outputSchemaJson = """{"memoryId":"string"}""",
            permissionRequirements = "Google Sign-In + Owner Firestore Rules",
            category = ApprovalCategory.MEMORY,
            riskLevel = RiskLevel.LOW,
            requiresApproval = false,
            operationalStatus = ToolOperationalStatus.LIVE_CLOUD
        ),
        ModularToolSpec(
            name = "search_memory",
            displayNameEn = "Search Personal Memory",
            displayNameBn = "মেমরি অনুসন্ধান",
            description = "Queries stored personal memories to provide contextual continuity across agents.",
            inputSchemaJson = """{"query":"string"}""",
            outputSchemaJson = """{"count":"int","matches":"PersonalMemory[]"}""",
            permissionRequirements = "Google Sign-In + Owner Firestore Rules",
            category = ApprovalCategory.MEMORY,
            riskLevel = RiskLevel.LOW,
            requiresApproval = false,
            operationalStatus = ToolOperationalStatus.LIVE_CLOUD
        ),
        ModularToolSpec(
            name = "export_file_share",
            displayNameEn = "File & Transcript Exporter",
            displayNameBn = "ফাইল এক্সপোর্টার",
            description = "Exports chats, code bundles, research reports, or MP4 videos through Android Share Sheet & FileProvider.",
            inputSchemaJson = """{"title":"string","mimeType":"string","contentOrPath":"string"}""",
            outputSchemaJson = """{"shared":"boolean"}""",
            permissionRequirements = "Android FileProvider + Share Sheet",
            category = ApprovalCategory.FILE_SYSTEM,
            riskLevel = RiskLevel.LOW,
            requiresApproval = false,
            operationalStatus = ToolOperationalStatus.LIVE_ON_DEVICE
        ),
        ModularToolSpec(
            name = "cloud_video_clip_api",
            displayNameEn = "External Cloud Video Clip API",
            displayNameBn = "ক্লাউড ভিডিও ক্লিপ এপিআই",
            description = "Optional pluggable connector for third-party AI video clip generators (Veo/Runway/Luma). Not connected until you supply an API key.",
            inputSchemaJson = """{"prompt":"string","durationSeconds":"int","aspectRatio":"string"}""",
            outputSchemaJson = """{"clipUrl":"string"}""",
            permissionRequirements = "User API Key in Secrets + Billing",
            category = ApprovalCategory.AUTOMATION,
            riskLevel = RiskLevel.MEDIUM,
            requiresApproval = true,
            operationalStatus = ToolOperationalStatus.NOT_CONNECTED
        ),
        ModularToolSpec(
            name = "publish_social_content",
            displayNameEn = "Direct Social Publishing Connector",
            displayNameBn = "সরাসরি সোশ্যাল পাবলিশিং",
            description = "Direct upload to YouTube/TikTok/Facebook APIs. Requires explicit OAuth scopes & human approval (use Share Sheet until connected).",
            inputSchemaJson = """{"platform":"YOUTUBE|TIKTOK|FACEBOOK","videoPath":"string","title":"string"}""",
            outputSchemaJson = """{"postUrl":"string"}""",
            permissionRequirements = "Platform OAuth + Explicit Human Approval",
            category = ApprovalCategory.MESSAGING,
            riskLevel = RiskLevel.HIGH,
            requiresApproval = true,
            operationalStatus = ToolOperationalStatus.NOT_CONNECTED
        ),
        ModularToolSpec(
            name = "process_payment",
            displayNameEn = "Payment Gateway Connector",
            displayNameBn = "পেমেন্ট কানেক্টর",
            description = "Financial transactions are strictly blocked without explicit approval; no payment gateway is attached.",
            inputSchemaJson = """{"recipient":"string","amount":"number","currency":"string"}""",
            outputSchemaJson = """{"transactionId":"string"}""",
            permissionRequirements = "CRITICAL Approval Gate • Not Connected",
            category = ApprovalCategory.PAYMENT,
            riskLevel = RiskLevel.CRITICAL,
            requiresApproval = true,
            operationalStatus = ToolOperationalStatus.NOT_CONNECTED
        ),
        ModularToolSpec(
            name = "send_message",
            displayNameEn = "Autonomous Messaging Sender",
            displayNameBn = "মেসেজিং কানেক্টর",
            description = "Background SMS/WhatsApp/Email dispatch is blocked without explicit approval; connector not attached.",
            inputSchemaJson = """{"channel":"SMS|EMAIL|CHAT","recipient":"string","body":"string"}""",
            outputSchemaJson = """{"messageId":"string"}""",
            permissionRequirements = "HIGH Approval Gate • Not Connected",
            category = ApprovalCategory.MESSAGING,
            riskLevel = RiskLevel.HIGH,
            requiresApproval = true,
            operationalStatus = ToolOperationalStatus.NOT_CONNECTED
        ),
        ModularToolSpec(
            name = "delete_file",
            displayNameEn = "Destructive File Deletion Tool",
            displayNameBn = "ফাইল ডিলিট টুল",
            description = "Deleting external device files is strictly gated and disabled for safety.",
            inputSchemaJson = """{"targetPath":"string"}""",
            outputSchemaJson = """{"deleted":"boolean"}""",
            permissionRequirements = "CRITICAL Approval Gate • Disabled for Device Safety",
            category = ApprovalCategory.FILE_SYSTEM,
            riskLevel = RiskLevel.CRITICAL,
            requiresApproval = true,
            operationalStatus = ToolOperationalStatus.NOT_CONNECTED
        ),
        ModularToolSpec(
            name = "modify_account",
            displayNameEn = "Account Settings Connector",
            displayNameBn = "অ্যাকাউন্ট পরিবর্তন টুল",
            description = "External account or credential changes are strictly blocked without explicit approval; not connected.",
            inputSchemaJson = """{"provider":"string","setting":"string"}""",
            outputSchemaJson = """{"updated":"boolean"}""",
            permissionRequirements = "CRITICAL Approval Gate • Not Connected",
            category = ApprovalCategory.ACCOUNT,
            riskLevel = RiskLevel.CRITICAL,
            requiresApproval = true,
            operationalStatus = ToolOperationalStatus.NOT_CONNECTED
        )
    )

    fun mergeWithCustomTools(customTools: List<CustomToolSpec>): List<ModularToolSpec> {
        val dynamicSpecs = customTools.map { custom ->
            ModularToolSpec(
                name = custom.name,
                displayNameEn = custom.displayName,
                displayNameBn = custom.displayName,
                description = custom.description,
                inputSchemaJson = custom.inputSchemaJson,
                outputSchemaJson = custom.outputSchemaJson,
                permissionRequirements = custom.permissionNote,
                category = ApprovalCategory.AUTOMATION,
                riskLevel = if (custom.requiresApproval) RiskLevel.HIGH else RiskLevel.MEDIUM,
                requiresApproval = custom.requiresApproval,
                operationalStatus = if (custom.enabled) ToolOperationalStatus.CUSTOM_WEBHOOK else ToolOperationalStatus.NOT_CONNECTED,
                isCustom = true,
                customToolId = custom.id,
                endpointUrl = custom.endpointUrl,
                httpMethod = custom.httpMethod
            )
        }
        return builtInTools + dynamicSpecs
    }

    fun validatePublicHttpsUrl(rawUrl: String, resolveDns: Boolean = true): Result<String> {
        val cleanUrl = rawUrl.trim()
        if (cleanUrl.isEmpty() || !cleanUrl.startsWith("https://", ignoreCase = true)) {
            return Result.failure(IllegalArgumentException("Only public HTTPS URLs are permitted."))
        }
        val uri = try {
            URI(cleanUrl)
        } catch (_: Exception) {
            return Result.failure(IllegalArgumentException("Invalid URL format."))
        }
        if (!uri.scheme.equals("https", ignoreCase = true)) {
            return Result.failure(IllegalArgumentException("Only HTTPS scheme is allowed."))
        }
        if (!uri.rawUserInfo.isNullOrBlank()) {
            return Result.failure(IllegalArgumentException("URLs with embedded credentials are not allowed."))
        }
        val host = uri.host?.trim()?.lowercase().orEmpty()
        if (host.isEmpty()) {
            return Result.failure(IllegalArgumentException("URL must include a valid host name."))
        }
        if (isBlockedHostLiteral(host)) {
            return Result.failure(IllegalArgumentException("Local or private network addresses are blocked for security."))
        }
        if (resolveDns) {
            val addresses = try {
                InetAddress.getAllByName(host)
            } catch (_: Exception) {
                return Result.failure(IllegalArgumentException("Unable to resolve host '$host'."))
            }
            if (addresses.isEmpty() || addresses.any { isPrivateOrReservedAddress(it) }) {
                return Result.failure(IllegalArgumentException("Target host resolves to a restricted local or private network address."))
            }
        }
        return Result.success(cleanUrl)
    }

    private fun isBlockedHostLiteral(host: String): Boolean {
        val normalized = host.removePrefix("[").removeSuffix("]")
        if (normalized == "localhost" ||
            normalized.endsWith(".localhost") ||
            normalized.endsWith(".local") ||
            normalized.endsWith(".internal") ||
            normalized == "0.0.0.0" ||
            normalized == "::1" ||
            normalized == "::"
        ) {
            return true
        }
        if (normalized.startsWith("127.") ||
            normalized.startsWith("10.") ||
            normalized.startsWith("192.168.") ||
            normalized.startsWith("169.254.") ||
            normalized.startsWith("0.")
        ) {
            return true
        }
        val parts = normalized.split(".")
        if (parts.size == 4) {
            val b0 = parts[0].toIntOrNull()
            val b1 = parts[1].toIntOrNull()
            if (b0 == 172 && b1 != null && b1 in 16..31) return true
            if (b0 == 100 && b1 != null && b1 in 64..127) return true
        }
        if (normalized.startsWith("fc") || normalized.startsWith("fd") || normalized.startsWith("fe80")) {
            if (normalized.contains(':')) return true
        }
        return false
    }

    private fun isPrivateOrReservedAddress(addr: InetAddress): Boolean {
        if (addr.isAnyLocalAddress ||
            addr.isLoopbackAddress ||
            addr.isLinkLocalAddress ||
            addr.isSiteLocalAddress ||
            addr.isMulticastAddress
        ) {
            return true
        }
        val bytes = addr.address
        if (addr is Inet4Address && bytes.size == 4) {
            val b0 = bytes[0].toInt() and 0xFF
            val b1 = bytes[1].toInt() and 0xFF
            if (b0 == 0 || b0 == 10 || b0 == 127) return true
            if (b0 == 169 && b1 == 254) return true
            if (b0 == 172 && b1 in 16..31) return true
            if (b0 == 192 && b1 == 168) return true
            if (b0 == 100 && b1 in 64..127) return true
        } else if (addr is Inet6Address && bytes.size == 16) {
            val first = bytes[0].toInt() and 0xFF
            val second = bytes[1].toInt() and 0xFF
            // Unique local fc00::/7 or link-local fe80::/10
            if ((first and 0xFE) == 0xFC) return true
            if (first == 0xFE && (second and 0xC0) == 0x80) return true
        }
        return false
    }

    suspend fun fetchPublicHttpsText(url: String): Result<Pair<String, String>> = withContext(Dispatchers.IO) {
        val cleanUrl = validatePublicHttpsUrl(url, resolveDns = true).getOrElse {
            return@withContext Result.failure(it)
        }
        try {
            val req = Request.Builder()
                .url(cleanUrl)
                .header("User-Agent", "RC-Android-Research-Agent/1.0")
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (resp.isRedirect) {
                    return@withContext Result.failure(Exception("Redirects are blocked for URL safety (HTTP ${resp.code})."))
                }
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(Exception("HTTP ${resp.code}: ${resp.message}"))
                }
                val rawBody = resp.body?.string().orEmpty().take(40_000)
                val titleMatch = Regex("<title[^>]*>(.*?)</title>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
                    .find(rawBody)?.groupValues?.getOrNull(1)?.replace(Regex("\\s+"), " ")?.trim()
                    ?: cleanUrl
                val cleaned = rawBody
                    .replace(Regex("<script[\\s\\S]*?</script>", RegexOption.IGNORE_CASE), " ")
                    .replace(Regex("<style[\\s\\S]*?</style>", RegexOption.IGNORE_CASE), " ")
                    .replace(Regex("<[^>]+>"), " ")
                    .replace(Regex("&nbsp;|&amp;|&lt;|&gt;|&quot;"), " ")
                    .replace(Regex("\\s+"), " ")
                    .trim()
                    .take(4500)
                Result.success(titleMatch to cleaned)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun invokeCustomWebhook(tool: CustomToolSpec, payloadJson: String): Result<String> = withContext(Dispatchers.IO) {
        if (!tool.enabled) {
            return@withContext Result.failure(IllegalStateException("Tool '${tool.displayName}' is disabled."))
        }
        val safeUrl = validatePublicHttpsUrl(tool.endpointUrl, resolveDns = true).getOrElse {
            return@withContext Result.failure(it)
        }
        try {
            val builder = Request.Builder()
                .url(safeUrl)
                .header("User-Agent", "RC-Android-ToolRegistry/1.0")
            if (tool.httpMethod.equals("POST", ignoreCase = true)) {
                val body = payloadJson.ifBlank { "{}" }.toRequestBody("application/json; charset=utf-8".toMediaType())
                builder.post(body)
            } else {
                builder.get()
            }
            httpClient.newCall(builder.build()).execute().use { resp ->
                if (resp.isRedirect) {
                    return@withContext Result.failure(Exception("Webhook redirect blocked for safety (HTTP ${resp.code})."))
                }
                val bodyText = resp.body?.string().orEmpty().take(1200)
                if (resp.isSuccessful) {
                    Result.success("HTTP ${resp.code}: ${bodyText.ifBlank { "OK" }}")
                } else {
                    Result.failure(Exception("HTTP ${resp.code}: ${bodyText.ifBlank { resp.message }}"))
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun openUrlInBrowser(context: Context, url: String): Boolean {
        val clean = url.trim()
        if (!clean.startsWith("https://") && !clean.startsWith("http://")) return false
        return try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(clean)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun openEmailComposer(context: Context, subject: String, body: String, recipient: String = ""): Boolean {
        return try {
            val intent = Intent(Intent.ACTION_SENDTO).apply {
                data = Uri.parse("mailto:${Uri.encode(recipient)}")
                putExtra(Intent.EXTRA_SUBJECT, subject)
                putExtra(Intent.EXTRA_TEXT, body)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }
}
