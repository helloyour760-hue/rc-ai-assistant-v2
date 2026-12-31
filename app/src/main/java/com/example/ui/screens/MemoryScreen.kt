package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.AppLanguage
import com.example.core.JarvisCopy
import com.example.data.model.MemoryCategory
import com.example.data.model.PersonalMemory
import com.example.ui.StreamUiState
import com.example.ui.components.HudEmptyState
import com.example.ui.components.StatusPill
import com.example.ui.theme.BorderGlow
import com.example.ui.theme.CobaltPulse
import com.example.ui.theme.DeepAbyss
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.MidnightNavy
import com.example.ui.theme.SlateBlueSurface
import com.example.ui.theme.StatusCrimson
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun MemoryScreen(
    copy: JarvisCopy,
    language: AppLanguage,
    memoriesState: StreamUiState<List<PersonalMemory>>,
    onAddMemory: (String, String, MemoryCategory, Boolean) -> Unit,
    onUpdateMemory: (String, String, String, MemoryCategory, Boolean) -> Unit,
    onTogglePin: (PersonalMemory) -> Unit,
    onDeleteMemory: (PersonalMemory) -> Unit
) {
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<MemoryCategory?>(null) }
    var showDialog by remember { mutableStateOf(false) }
    var editingMemory by remember { mutableStateOf<PersonalMemory?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DeepAbyss)
    ) {
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item(key = "memory_header") {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Psychology,
                            contentDescription = null,
                            tint = ElectricCyan,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = copy.memoryTitle.uppercase(),
                            style = MaterialTheme.typography.titleMedium,
                            color = ElectricCyan
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = copy.memorySubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = null,
                                tint = ElectricCyan
                            )
                        },
                        placeholder = { Text(copy.memorySearchHint, color = TextMuted) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ElectricCyan,
                            unfocusedBorderColor = ElectricCyan.copy(alpha = 0.35f),
                            focusedContainerColor = MidnightNavy,
                            unfocusedContainerColor = MidnightNavy,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("memory_search_input")
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = selectedCategory == null,
                            onClick = { selectedCategory = null },
                            label = { Text(if (language == AppLanguage.BENGALI) "সব" else "All") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ElectricCyan,
                                selectedLabelColor = DeepAbyss,
                                containerColor = SlateBlueSurface,
                                labelColor = TextSecondary
                            )
                        )
                        MemoryCategory.entries.forEach { category ->
                            FilterChip(
                                selected = selectedCategory == category,
                                onClick = {
                                    selectedCategory = if (selectedCategory == category) null else category
                                },
                                label = {
                                    Text(
                                        if (language == AppLanguage.BENGALI) category.labelBn else category.labelEn
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ElectricCyan,
                                    selectedLabelColor = DeepAbyss,
                                    containerColor = SlateBlueSurface,
                                    labelColor = TextSecondary
                                )
                            )
                        }
                    }
                }
            }

            when (memoriesState) {
                is StreamUiState.Loading -> {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = ElectricCyan)
                        }
                    }
                }

                is StreamUiState.Error -> {
                    item {
                        HudEmptyState(
                            icon = Icons.Default.Psychology,
                            title = "Memory Sync Error",
                            body = memoriesState.message
                        )
                    }
                }

                is StreamUiState.Success -> {
                    val filtered = memoriesState.data.filter { mem ->
                        val catMatch = selectedCategory == null || mem.category == selectedCategory?.name
                        val q = searchQuery.trim()
                        val queryMatch = q.isEmpty() ||
                            mem.title.contains(q, ignoreCase = true) ||
                            mem.content.contains(q, ignoreCase = true)
                        catMatch && queryMatch
                    }

                    if (filtered.isEmpty()) {
                        item {
                            HudEmptyState(
                                icon = Icons.Default.Psychology,
                                title = copy.emptyMemoryTitle,
                                body = copy.emptyMemoryBody
                            )
                        }
                    } else {
                        items(filtered, key = { it.id }) { memory ->
                            MemoryItemCard(
                                memory = memory,
                                copy = copy,
                                language = language,
                                onTogglePin = { onTogglePin(memory) },
                                onEdit = {
                                    editingMemory = memory
                                    showDialog = true
                                },
                                onDelete = { onDeleteMemory(memory) }
                            )
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = {
                editingMemory = null
                showDialog = true
            },
            containerColor = ElectricCyan,
            contentColor = DeepAbyss,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(18.dp)
                .testTag("add_memory_fab")
        ) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = copy.addMemoryButton
            )
        }
    }

    if (showDialog) {
        MemoryEditorDialog(
            copy = copy,
            language = language,
            existing = editingMemory,
            onDismiss = {
                showDialog = false
                editingMemory = null
            },
            onSave = { title, content, category, pinned ->
                val current = editingMemory
                if (current == null) {
                    onAddMemory(title, content, category, pinned)
                } else {
                    onUpdateMemory(current.id, title, content, category, pinned)
                }
                showDialog = false
                editingMemory = null
            }
        )
    }
}

@Composable
private fun MemoryItemCard(
    memory: PersonalMemory,
    copy: JarvisCopy,
    language: AppLanguage,
    onTogglePin: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val category = MemoryCategory.safeValueOf(memory.category)
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MidnightNavy,
        border = BorderStroke(
            1.dp,
            if (memory.pinned) ElectricCyan.copy(alpha = 0.78f) else ElectricCyan.copy(alpha = 0.35f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("memory_card_${memory.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusPill(
                    text = if (language == AppLanguage.BENGALI) category.labelBn else category.labelEn,
                    color = CobaltPulse
                )
                if (memory.pinned) {
                    Spacer(modifier = Modifier.width(6.dp))
                    StatusPill(text = copy.pinnedBadge, color = ElectricCyan)
                }
                if (memory.source == "AGENT_APPROVED") {
                    Spacer(modifier = Modifier.width(6.dp))
                    StatusPill(text = "AGENT", color = StatusEmerald)
                }
                Spacer(modifier = Modifier.weight(1f))
                IconButton(onClick = onTogglePin) {
                    Icon(
                        imageVector = if (memory.pinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                        contentDescription = "Pin memory",
                        tint = if (memory.pinned) ElectricCyan else TextSecondary
                    )
                }
                IconButton(onClick = onEdit) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "Edit memory",
                        tint = TextSecondary
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = copy.deleteButton,
                        tint = StatusCrimson
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = memory.title,
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = memory.content,
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
        }
    }
}

@Composable
private fun MemoryEditorDialog(
    copy: JarvisCopy,
    language: AppLanguage,
    existing: PersonalMemory?,
    onDismiss: () -> Unit,
    onSave: (String, String, MemoryCategory, Boolean) -> Unit
) {
    var title by rememberSaveable(existing?.id) { mutableStateOf(existing?.title.orEmpty()) }
    var content by rememberSaveable(existing?.id) { mutableStateOf(existing?.content.orEmpty()) }
    var category by remember(existing?.id) {
        mutableStateOf(MemoryCategory.safeValueOf(existing?.category))
    }
    var pinned by rememberSaveable(existing?.id) { mutableStateOf(existing?.pinned ?: false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MidnightNavy,
        title = {
            Text(
                text = if (existing == null) copy.addMemoryButton else existing.title,
                color = ElectricCyan
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { if (it.length <= 120) title = it },
                    placeholder = { Text(copy.memoryTitleHint, color = TextMuted) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("memory_title_input")
                )
                OutlinedTextField(
                    value = content,
                    onValueChange = { if (it.length <= 2000) content = it },
                    placeholder = { Text(copy.memoryContentHint, color = TextMuted) },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("memory_content_input")
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MemoryCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = {
                                Text(if (language == AppLanguage.BENGALI) cat.labelBn else cat.labelEn)
                            }
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = copy.pinnedBadge,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary
                    )
                    Switch(checked = pinned, onCheckedChange = { pinned = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(title.trim(), content.trim(), category, pinned) },
                enabled = title.isNotBlank() && content.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ElectricCyan,
                    contentColor = DeepAbyss
                ),
                modifier = Modifier.testTag("save_memory_button")
            ) {
                Text(copy.saveButton)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(copy.cancelButton, color = TextSecondary)
            }
        }
    )
}
