package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.AppLanguage
import com.example.core.JarvisCopy
import com.example.data.model.ChatMessage
import com.example.data.model.InputSource
import com.example.data.model.MessageRole
import com.example.ui.theme.BorderGlow
import com.example.ui.theme.DeepAbyss
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.MidnightNavy
import com.example.ui.theme.NeonCyanGlow
import com.example.ui.theme.SlateBlueSurface
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusCrimson
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.UserBubbleBlue
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ChatsDrawerOverlay(
    messages: List<ChatMessage>,
    memoryCount: Int,
    planCount: Int,
    copy: JarvisCopy,
    language: AppLanguage,
    onSpeakText: (String) -> Unit,
    onCreatePlan: (String) -> Unit,
    onClearAll: () -> Unit,
    onClose: () -> Unit
) {
    val isBn = language == AppLanguage.BENGALI
    var showStats by rememberSaveable { mutableStateOf(false) }
    var showSearch by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }

    BackHandler(onBack = onClose)

    val filteredMessages = remember(messages, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) messages
        else messages.filter { it.content.contains(q, ignoreCase = true) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.65f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClose
            )
    ) {
        Surface(
            color = Color(0xFF050810),
            border = BorderStroke(1.dp, BorderGlow.copy(alpha = 0.55f)),
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(0.88f)
                .widthIn(max = 420.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .testTag("chats_drawer_panel")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(16.dp)
            ) {
                // Header: Chats + circular red close X
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (isBn) "চ্যাট ইতিহাস" else "Chats",
                        style = MaterialTheme.typography.headlineMedium,
                        color = TextPrimary
                    )
                    Surface(
                        onClick = onClose,
                        shape = CircleShape,
                        color = StatusCrimson,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("close_chats_drawer")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Close chats",
                                tint = DeepAbyss,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Top 3 Action Chips: Statistics (cyan), Search (amber), Clear All (crimson)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DrawerActionChip(
                        label = if (isBn) "পরিসংখ্যান" else "Statistics",
                        icon = Icons.Default.BarChart,
                        accentColor = ElectricCyan,
                        active = showStats,
                        onClick = { showStats = !showStats },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("chats_stats_chip")
                    )
                    DrawerActionChip(
                        label = if (isBn) "খুঁজুন" else "Search",
                        icon = Icons.Default.Search,
                        accentColor = StatusAmber,
                        active = showSearch,
                        onClick = {
                            showSearch = !showSearch
                            if (!showSearch) searchQuery = ""
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("chats_search_chip")
                    )
                    DrawerActionChip(
                        label = if (isBn) "সব মুছুন" else "Clear All",
                        icon = Icons.Default.DeleteOutline,
                        accentColor = StatusCrimson,
                        active = false,
                        onClick = onClearAll,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("chats_clear_chip")
                    )
                }

                // Expandable Statistics card
                AnimatedVisibility(visible = showStats) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MidnightNavy,
                        border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            val voiceCount = messages.count { it.inputSource == InputSource.VOICE.name }
                            StatPillColumn(
                                label = if (isBn) "বার্তা" else "Messages",
                                value = messages.size.toString(),
                                color = ElectricCyan
                            )
                            StatPillColumn(
                                label = if (isBn) "ভয়েস" else "Voice",
                                value = voiceCount.toString(),
                                color = StatusEmerald
                            )
                            StatPillColumn(
                                label = if (isBn) "প্ল্যান" else "Plans",
                                value = planCount.toString(),
                                color = StatusAmber
                            )
                            StatPillColumn(
                                label = if (isBn) "মেমরি" else "Memories",
                                value = memoryCount.toString(),
                                color = ElectricCyan
                            )
                        }
                    }
                }

                // Expandable Search box
                AnimatedVisibility(visible = showSearch) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = {
                            Text(
                                text = if (isBn) "চ্যাটে খুঁজুন..." else "Filter messages...",
                                color = TextMuted
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = StatusAmber,
                            unfocusedBorderColor = StatusAmber.copy(alpha = 0.5f),
                            focusedContainerColor = MidnightNavy,
                            unfocusedContainerColor = MidnightNavy,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp)
                            .testTag("chats_search_input")
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Message list in the exact bold royal-blue user + neon-cyan outlined Jarvis style
                if (filteredMessages.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (isBn) "কোনো চ্যাট ইতিহাস নেই।" else "No conversation history yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(filteredMessages, key = { it.id }) { msg ->
                            DrawerChatBubble(
                                message = msg,
                                copy = copy,
                                onSpeak = { onSpeakText(msg.content) },
                                onCreatePlan = {
                                    onClose()
                                    onCreatePlan(msg.content)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DrawerActionChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accentColor: Color,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (active) accentColor.copy(alpha = 0.22f) else MidnightNavy,
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.8f)),
        modifier = modifier.height(42.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = accentColor,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun StatPillColumn(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            color = color
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary
        )
    }
}

@Composable
private fun DrawerChatBubble(
    message: ChatMessage,
    copy: JarvisCopy,
    onSpeak: () -> Unit,
    onCreatePlan: () -> Unit
) {
    val isUser = MessageRole.safeValueOf(message.role) == MessageRole.USER
    val formattedStamp = remember(message.createdAt) {
        val date = message.createdAt?.toDate() ?: Date()
        SimpleDateFormat("M/d/yyyy, h:mm a", Locale.US).format(date)
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = if (isUser) UserBubbleBlue else Color(0xFF060E1A),
            border = if (isUser) null else BorderStroke(1.5.dp, NeonCyanGlow.copy(alpha = 0.85f)),
            modifier = Modifier.widthIn(max = 290.dp)
        ) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (isUser && message.inputSource == InputSource.VOICE.name) {
                        Icon(
                            imageVector = Icons.Default.Mic,
                            contentDescription = "Voice",
                            tint = Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.size(13.dp)
                        )
                    }
                    Text(
                        text = if (isUser) formattedStamp else "RC • $formattedStamp",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isUser) Color.White.copy(alpha = 0.85f) else ElectricCyan
                    )
                }

                Spacer(modifier = Modifier.height(5.dp))

                Text(
                    text = message.content,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White
                )

                Spacer(modifier = Modifier.height(8.dp))

                if (!isUser) {
                    Surface(
                        onClick = onSpeak,
                        shape = RoundedCornerShape(8.dp),
                        color = SlateBlueSurface,
                        border = BorderStroke(0.5.dp, ElectricCyan.copy(alpha = 0.5f))
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = copy.speakResponse,
                                tint = ElectricCyan,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = copy.speakResponse,
                                style = MaterialTheme.typography.labelSmall,
                                color = ElectricCyan
                            )
                        }
                    }
                } else {
                    Surface(
                        onClick = onCreatePlan,
                        shape = RoundedCornerShape(8.dp),
                        color = DeepAbyss.copy(alpha = 0.35f)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.AccountTree,
                                contentDescription = copy.makePlanAction,
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = copy.makePlanAction,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }
    }
}
