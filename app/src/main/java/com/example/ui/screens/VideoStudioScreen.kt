package com.example.ui.screens

import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.AppLanguage
import com.example.data.model.VideoFormat
import com.example.data.model.VideoProject
import com.example.data.model.VideoProjectStatus
import com.example.domain.voice.VoicePersonality
import com.example.ui.StreamUiState
import com.example.ui.VideoLiveProgress
import com.example.ui.components.HudEmptyState
import com.example.ui.components.StatusPill
import com.example.ui.theme.CobaltPulse
import com.example.ui.theme.DeepAbyss
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.MidnightNavy
import com.example.ui.theme.SlateBlueSurface
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusCrimson
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.StatusViolet
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.io.File

@Composable
fun VideoStudioScreen(
    language: AppLanguage,
    voicePersonality: VoicePersonality,
    prefilledTopic: String,
    videoProjectsState: StreamUiState<List<VideoProject>>,
    liveProgress: VideoLiveProgress,
    onStartProduction: (
        topic: String,
        format: VideoFormat,
        aspectRatio: String,
        durationSeconds: Int,
        languageCode: String,
        voicePersonality: VoicePersonality
    ) -> Unit,
    onCancelProduction: () -> Unit,
    onPlayVideo: (VideoProject) -> Unit,
    onSaveToGallery: (VideoProject) -> Unit,
    onShareVideo: (VideoProject) -> Unit,
    onDeleteProject: (VideoProject) -> Unit
) {
    var topicInput by rememberSaveable { mutableStateOf(prefilledTopic) }
    var selectedFormat by remember { mutableStateOf(VideoFormat.YOUTUBE_LONG) }
    var selectedAspectRatio by rememberSaveable { mutableStateOf("16:9") }
    var selectedDurationSec by rememberSaveable { mutableIntStateOf(60) }
    var productionLangCode by rememberSaveable { mutableStateOf(language.code) }

    LaunchedEffect(prefilledTopic) {
        if (prefilledTopic.isNotBlank()) {
            topicInput = prefilledTopic
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .background(DeepAbyss)
    ) {
        item(key = "studio_composer") {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MidnightNavy,
                border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.MovieCreation,
                            contentDescription = null,
                            tint = ElectricCyan,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (language == AppLanguage.BENGALI) "RC ভিডিও অটোমেশন স্টুডিও" else "RC VIDEO AUTOMATION STUDIO",
                            style = MaterialTheme.typography.titleMedium,
                            color = ElectricCyan
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (language == AppLanguage.BENGALI) {
                            "১৪-ধাপের স্বয়ংক্রিয় ভিডিও পাইপলাইন: গুগল সার্চ রিসার্চ → স্ক্রিপ্ট → স্টোরিবোর্ড → এআই ভিজ্যুয়াল → ভয়েসওভার → সাবটাইটেল → আসল MP4 রেন্ডার।"
                        } else {
                            "14-stage autonomous production: Search Research → Trends → Script → Storyboard → Nano Banana 2.1 Visuals → TTS Voiceover → Subtitles → Real On-Device MP4."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = topicInput,
                        onValueChange = { if (it.length <= 280) topicInput = it },
                        placeholder = {
                            Text(
                                text = if (language == AppLanguage.BENGALI) {
                                    "ভিডিওর বিষয় লিখুন (যেমন: কোয়ান্টাম কম্পিউটিং কীভাবে কাজ করে)"
                                } else {
                                    "Topic (e.g. How Autonomous AI Agents Work in 2026)"
                                },
                                color = TextMuted
                            )
                        },
                        minLines = 2,
                        maxLines = 3,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ElectricCyan,
                            unfocusedBorderColor = ElectricCyan.copy(alpha = 0.35f),
                            focusedContainerColor = DeepAbyss,
                            unfocusedContainerColor = DeepAbyss,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("video_topic_input")
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = if (language == AppLanguage.BENGALI) "ফরম্যাট নির্বাচন করুন" else "VIDEO FORMAT",
                        style = MaterialTheme.typography.labelSmall,
                        color = ElectricCyan
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        VideoFormat.entries.forEach { fmt ->
                            FilterChip(
                                selected = selectedFormat == fmt,
                                onClick = {
                                    selectedFormat = fmt
                                    selectedAspectRatio = fmt.defaultAspectRatio
                                    selectedDurationSec = fmt.defaultDurationSeconds
                                },
                                label = { Text(if (language == AppLanguage.BENGALI) fmt.labelBn else fmt.labelEn) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ElectricCyan,
                                    selectedLabelColor = DeepAbyss,
                                    containerColor = SlateBlueSurface,
                                    labelColor = TextSecondary
                                ),
                                modifier = Modifier.testTag("video_format_${fmt.name.lowercase()}")
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        listOf("16:9", "9:16", "1:1").forEach { ratio ->
                            FilterChip(
                                selected = selectedAspectRatio == ratio,
                                onClick = { selectedAspectRatio = ratio },
                                label = { Text(ratio) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CobaltPulse,
                                    selectedLabelColor = TextPrimary,
                                    containerColor = SlateBlueSurface,
                                    labelColor = TextSecondary
                                )
                            )
                        }
                        listOf(30, 60, 90, 120).forEach { sec ->
                            FilterChip(
                                selected = selectedDurationSec == sec,
                                onClick = { selectedDurationSec = sec },
                                label = { Text("${sec}s") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = StatusViolet,
                                    selectedLabelColor = TextPrimary,
                                    containerColor = SlateBlueSurface,
                                    labelColor = TextSecondary
                                )
                            )
                        }
                        FilterChip(
                            selected = productionLangCode == "en",
                            onClick = { productionLangCode = "en" },
                            label = { Text("EN") }
                        )
                        FilterChip(
                            selected = productionLangCode == "bn",
                            onClick = { productionLangCode = "bn" },
                            label = { Text("বাংলা") }
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Honest status notice for external cloud motion-clip & direct upload APIs
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = SlateBlueSurface,
                        border = BorderStroke(1.dp, StatusAmber.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (language == AppLanguage.BENGALI) {
                                "সক্রিয়: রিসার্চ + স্ক্রিপ্ট + Nano Banana 2.1 ভিজ্যুয়াল + Android TTS ভয়েসওভার + অন-ডিভাইস MP4 রেন্ডার। ক্লাউড মোশন-ক্লিপ API ও সরাসরি আপলোড অসংযুক্ত (গ্যালারি/শেয়ার ব্যবহার করুন)।"
                            } else {
                                "LIVE: Grounded Research + Script + Nano Banana 2.1 Visuals + Android TTS Narration + On-Device MP4 Render. External cloud motion-clip API & direct YouTube/TikTok auto-upload are NOT CONNECTED (use Save to Movies / Share)."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                            modifier = Modifier.padding(10.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    if (liveProgress.isRunning) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = DeepAbyss,
                            border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.6f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    StatusPill(text = "STAGE ${liveProgress.stage}/14", color = ElectricCyan)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = liveProgress.activeAgentName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = StatusAmber,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = liveProgress.stageLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextPrimary
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                LinearProgressIndicator(
                                    progress = { (liveProgress.stage / 14f).coerceIn(0.05f, 1f) },
                                    color = ElectricCyan,
                                    trackColor = SlateBlueSurface,
                                    modifier = Modifier.fillMaxWidth().height(6.dp)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                OutlinedButton(
                                    onClick = onCancelProduction,
                                    border = BorderStroke(1.dp, StatusCrimson.copy(alpha = 0.7f)),
                                    modifier = Modifier.testTag("cancel_video_production_button")
                                ) {
                                    Icon(Icons.Default.Cancel, contentDescription = null, tint = StatusCrimson, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Cancel Production", color = StatusCrimson)
                                }
                            }
                        }
                    } else {
                        Button(
                            onClick = {
                                onStartProduction(
                                    topicInput,
                                    selectedFormat,
                                    selectedAspectRatio,
                                    selectedDurationSec,
                                    productionLangCode,
                                    voicePersonality
                                )
                            },
                            enabled = topicInput.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = DeepAbyss),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("launch_video_studio_button")
                        ) {
                            Icon(Icons.Default.MovieCreation, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (language == AppLanguage.BENGALI) {
                                    "১৪-ধাপের ভিডিও তৈরি শুরু করুন"
                                } else {
                                    "Launch 14-Stage Video Production"
                                }
                            )
                        }
                    }
                }
            }
        }

        when (videoProjectsState) {
            is StreamUiState.Loading -> {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = ElectricCyan)
                    }
                }
            }

            is StreamUiState.Error -> {
                item {
                    HudEmptyState(
                        icon = Icons.Default.VideoLibrary,
                        title = "Studio Sync Error",
                        body = videoProjectsState.message
                    )
                }
            }

            is StreamUiState.Success -> {
                if (videoProjectsState.data.isEmpty()) {
                    item {
                        HudEmptyState(
                            icon = Icons.Default.VideoLibrary,
                            title = if (language == AppLanguage.BENGALI) "কোনো ভিডিও প্রোজেক্ট নেই" else "No Video Projects Yet",
                            body = if (language == AppLanguage.BENGALI) {
                                "উপরে যেকোনো টপিক লিখুন অথবা ভয়েসে বলুন: \"RC, create a complete YouTube video about...\""
                            } else {
                                "Enter a topic above or say in the HUD: \"RC, create a complete YouTube video about...\""
                            }
                        )
                    }
                } else {
                    items(videoProjectsState.data, key = { it.id }) { project ->
                        VideoProjectCard(
                            project = project,
                            language = language,
                            onPlay = { onPlayVideo(project) },
                            onSaveToGallery = { onSaveToGallery(project) },
                            onShare = { onShareVideo(project) },
                            onDelete = { onDeleteProject(project) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VideoProjectCard(
    project: VideoProject,
    language: AppLanguage,
    onPlay: () -> Unit,
    onSaveToGallery: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit
) {
    val status = VideoProjectStatus.safeValueOf(project.status)
    val statusColor = when (status) {
        VideoProjectStatus.COMPLETED -> StatusEmerald
        VideoProjectStatus.RUNNING -> ElectricCyan
        VideoProjectStatus.PARTIAL, VideoProjectStatus.CANCELLED -> StatusAmber
        VideoProjectStatus.FAILED -> StatusCrimson
        VideoProjectStatus.DRAFT -> TextSecondary
    }
    val scenes = remember(project.scenes) { project.parsedScenes() }
    val mp4Exists = remember(project.localVideoPath) {
        project.localVideoPath.isNotBlank() && File(project.localVideoPath).exists()
    }
    val thumbBitmap = remember(project.localThumbnailPath) {
        project.localThumbnailPath.takeIf { it.isNotBlank() }?.let { p ->
            val f = File(p)
            if (f.exists()) runCatching { BitmapFactory.decodeFile(f.absolutePath)?.asImageBitmap() }.getOrNull()
            else null
        }
    }
    var showDetails by remember(project.id) { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MidnightNavy,
        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("video_project_${project.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusPill(text = status.name, color = statusColor)
                Spacer(modifier = Modifier.width(6.dp))
                StatusPill(text = "${project.stageIndex}/14", color = ElectricCyan)
                Spacer(modifier = Modifier.width(6.dp))
                StatusPill(text = project.aspectRatio, color = CobaltPulse)
                Spacer(modifier = Modifier.weight(1f))
                IconButton(onClick = onDelete) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = "Delete video", tint = StatusCrimson)
                }
            }

            if (thumbBitmap != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Image(
                    bitmap = thumbBitmap,
                    contentDescription = "AI Generated Thumbnail",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(170.dp)
                        .clip(RoundedCornerShape(12.dp))
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = project.title.ifBlank { project.topic },
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (project.errorNote.isNotBlank()) {
                    project.errorNote
                } else {
                    "Stage ${project.stageIndex}/14 • ${project.format} • ${project.durationSeconds}s"
                },
                style = MaterialTheme.typography.bodySmall,
                color = statusColor
            )

            if (project.selectedTopicReason.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = project.selectedTopicReason,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (mp4Exists) {
                    Button(
                        onClick = onPlay,
                        colors = ButtonDefaults.buttonColors(containerColor = StatusEmerald, contentColor = DeepAbyss),
                        modifier = Modifier.testTag("play_video_${project.id}")
                    ) {
                        Icon(Icons.Default.PlayCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Play MP4")
                    }
                    OutlinedButton(
                        onClick = onSaveToGallery,
                        border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.6f)),
                        modifier = Modifier.testTag("save_gallery_${project.id}")
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Save to Movies", color = ElectricCyan)
                    }
                    OutlinedButton(
                        onClick = onShare,
                        border = BorderStroke(1.dp, CobaltPulse.copy(alpha = 0.7f)),
                        modifier = Modifier.testTag("share_video_${project.id}")
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, tint = CobaltPulse, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Share", color = CobaltPulse)
                    }
                }

                OutlinedButton(
                    onClick = { showDetails = !showDetails },
                    border = BorderStroke(1.dp, TextSecondary.copy(alpha = 0.4f))
                ) {
                    Text(
                        text = if (showDetails) "Hide Breakdown" else "Script, Storyboard & QA",
                        color = TextPrimary
                    )
                }
            }

            if (showDetails) {
                Spacer(modifier = Modifier.height(10.dp))
                if (project.qaReport.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = SlateBlueSurface,
                        border = BorderStroke(1.dp, StatusEmerald.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = project.qaReport,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextPrimary,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }

                if (scenes.isNotEmpty()) {
                    Text(
                        text = "STORYBOARD SCENES (${scenes.size})",
                        style = MaterialTheme.typography.labelSmall,
                        color = ElectricCyan
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    scenes.forEach { scene ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = DeepAbyss,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 6.dp)
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = "Scene ${scene.sceneNumber} (${scene.durationSeconds}s)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ElectricCyan
                                )
                                Text(
                                    text = scene.narration,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextPrimary
                                )
                                Text(
                                    text = "Visual: ${scene.visualPrompt}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextMuted
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
