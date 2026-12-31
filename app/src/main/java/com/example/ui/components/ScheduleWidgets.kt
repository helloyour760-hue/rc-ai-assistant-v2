package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.CalendarEvent
import com.example.data.model.ReminderItem
import com.example.ui.theme.BorderGlow
import com.example.ui.theme.ControlButtonBlue
import com.example.ui.theme.DeepAbyss
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.MidnightNavy
import com.example.ui.theme.SlateBlueSurface
import com.example.ui.theme.StatusCoral
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.SubtleDivider
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun TodaysEventsSection(
    isBn: Boolean,
    events: List<CalendarEvent>,
    onOpenAddDialog: () -> Unit,
    onDeleteEvent: (CalendarEvent) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.CalendarMonth,
                    contentDescription = null,
                    tint = ElectricCyan,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isBn) "আজকের ইভেন্ট" else "TODAY'S EVENTS",
                    style = MaterialTheme.typography.labelMedium,
                    color = ElectricCyan
                )
            }
            Surface(
                onClick = onOpenAddDialog,
                shape = RoundedCornerShape(8.dp),
                color = SlateBlueSurface,
                border = BorderStroke(0.75.dp, ElectricCyan.copy(alpha = 0.6f)),
                modifier = Modifier.testTag("add_event_button")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = if (isBn) "ইভেন্ট যোগ করুন" else "Add Event",
                        tint = ElectricCyan,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = if (isBn) "যোগ" else "Add",
                        style = MaterialTheme.typography.labelSmall,
                        color = ElectricCyan
                    )
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = DeepAbyss.copy(alpha = 0.72f),
            border = BorderStroke(1.dp, SubtleDivider),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (events.isEmpty()) {
                    Text(
                        text = if (isBn) "আজকের কোনো ইভেন্ট নেই" else "No events scheduled today",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted
                    )
                } else {
                    events.forEach { event ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = event.title,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextPrimary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = event.timeLabel.ifBlank { if (isBn) "সারাদিন" else "All day" },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ElectricCyan
                                )
                            }
                            IconButton(
                                onClick = { onDeleteEvent(event) },
                                modifier = Modifier
                                    .size(32.dp)
                                    .testTag("delete_event_${event.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DeleteOutline,
                                    contentDescription = if (isBn) "ইভেন্ট মুছুন" else "Delete event",
                                    tint = TextMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RemindersSection(
    isBn: Boolean,
    reminders: List<ReminderItem>,
    onOpenAddDialog: () -> Unit,
    onToggleReminder: (ReminderItem) -> Unit,
    onDeleteReminder: (ReminderItem) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Alarm,
                    contentDescription = null,
                    tint = StatusCoral,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isBn) "রিমাইন্ডার" else "REMINDERS",
                    style = MaterialTheme.typography.labelMedium,
                    color = ElectricCyan
                )
            }
            Surface(
                onClick = onOpenAddDialog,
                shape = RoundedCornerShape(8.dp),
                color = SlateBlueSurface,
                border = BorderStroke(0.75.dp, ElectricCyan.copy(alpha = 0.6f)),
                modifier = Modifier.testTag("add_reminder_button")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = if (isBn) "রিমাইন্ডার যোগ করুন" else "Add Reminder",
                        tint = ElectricCyan,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = if (isBn) "যোগ" else "Add",
                        style = MaterialTheme.typography.labelSmall,
                        color = ElectricCyan
                    )
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = DeepAbyss.copy(alpha = 0.72f),
            border = BorderStroke(1.dp, SubtleDivider),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (reminders.isEmpty()) {
                    Text(
                        text = if (isBn) "কোনো রিমাইন্ডার সেট করা নেই" else "No reminders set",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted
                    )
                } else {
                    reminders.forEach { reminder ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = { onToggleReminder(reminder) },
                                modifier = Modifier
                                    .size(32.dp)
                                    .testTag("toggle_reminder_${reminder.id}")
                            ) {
                                Icon(
                                    imageVector = if (reminder.completed) {
                                        Icons.Default.CheckCircle
                                    } else {
                                        Icons.Default.RadioButtonUnchecked
                                    },
                                    contentDescription = if (reminder.completed) "Completed" else "Mark complete",
                                    tint = if (reminder.completed) StatusEmerald else ElectricCyan,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(4.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = reminder.title,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        textDecoration = if (reminder.completed) {
                                            TextDecoration.LineThrough
                                        } else {
                                            TextDecoration.None
                                        }
                                    ),
                                    color = if (reminder.completed) TextMuted else TextPrimary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (reminder.timeLabel.isNotBlank()) {
                                    Text(
                                        text = reminder.timeLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (reminder.completed) TextMuted else ElectricCyan
                                    )
                                }
                            }
                            IconButton(
                                onClick = { onDeleteReminder(reminder) },
                                modifier = Modifier
                                    .size(32.dp)
                                    .testTag("delete_reminder_${reminder.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DeleteOutline,
                                    contentDescription = if (isBn) "রিমাইন্ডার মুছুন" else "Delete reminder",
                                    tint = TextMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AddEventDialog(
    isBn: Boolean,
    onAdd: (title: String, timeLabel: String) -> Unit,
    onDismiss: () -> Unit
) {
    var title by rememberSaveable { mutableStateOf("") }
    var timeLabel by rememberSaveable { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MidnightNavy,
        titleContentColor = ElectricCyan,
        textContentColor = TextPrimary,
        title = {
            Text(
                text = if (isBn) "আজকের ইভেন্ট যোগ করুন" else "Add Today's Event",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { if (it.length <= 120) title = it },
                    label = { Text(if (isBn) "ইভেন্টের নাম" else "Event title", color = TextSecondary) },
                    placeholder = { Text(if (isBn) "যেমন: টিম মিটিং" else "e.g. Team meeting", color = TextMuted) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ElectricCyan,
                        unfocusedBorderColor = BorderGlow,
                        focusedContainerColor = DeepAbyss,
                        unfocusedContainerColor = DeepAbyss,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("event_title_input")
                )
                OutlinedTextField(
                    value = timeLabel,
                    onValueChange = { if (it.length <= 40) timeLabel = it },
                    label = { Text(if (isBn) "সময়" else "Time", color = TextSecondary) },
                    placeholder = { Text(if (isBn) "যেমন: 2:00 PM" else "e.g. 2:00 PM", color = TextMuted) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ElectricCyan,
                        unfocusedBorderColor = BorderGlow,
                        focusedContainerColor = DeepAbyss,
                        unfocusedContainerColor = DeepAbyss,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("event_time_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isNotBlank()) {
                        onAdd(title.trim(), timeLabel.trim().ifBlank { "All day" })
                        onDismiss()
                    }
                },
                enabled = title.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ControlButtonBlue,
                    contentColor = Color.White
                ),
                modifier = Modifier.testTag("confirm_add_event_button")
            ) {
                Text(if (isBn) "সংরক্ষণ" else "Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isBn) "বাতিল" else "Cancel", color = TextSecondary)
            }
        }
    )
}

@Composable
fun AddReminderDialog(
    isBn: Boolean,
    onAdd: (title: String, timeLabel: String) -> Unit,
    onDismiss: () -> Unit
) {
    var title by rememberSaveable { mutableStateOf("") }
    var timeLabel by rememberSaveable { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MidnightNavy,
        titleContentColor = ElectricCyan,
        textContentColor = TextPrimary,
        title = {
            Text(
                text = if (isBn) "নতুন রিমাইন্ডার" else "New Reminder",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { if (it.length <= 160) title = it },
                    label = { Text(if (isBn) "রিমাইন্ডার" else "Reminder", color = TextSecondary) },
                    placeholder = { Text(if (isBn) "যেমন: প্রোজেক্ট রিপোর্ট পাঠানো" else "e.g. Review weekly goals", color = TextMuted) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ElectricCyan,
                        unfocusedBorderColor = BorderGlow,
                        focusedContainerColor = DeepAbyss,
                        unfocusedContainerColor = DeepAbyss,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reminder_title_input")
                )
                OutlinedTextField(
                    value = timeLabel,
                    onValueChange = { if (it.length <= 40) timeLabel = it },
                    label = { Text(if (isBn) "সময় (ঐচ্ছিক)" else "Time (optional)", color = TextSecondary) },
                    placeholder = { Text(if (isBn) "যেমন: 8:00 PM" else "e.g. 8:00 PM", color = TextMuted) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ElectricCyan,
                        unfocusedBorderColor = BorderGlow,
                        focusedContainerColor = DeepAbyss,
                        unfocusedContainerColor = DeepAbyss,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reminder_time_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isNotBlank()) {
                        onAdd(title.trim(), timeLabel.trim())
                        onDismiss()
                    }
                },
                enabled = title.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ControlButtonBlue,
                    contentColor = Color.White
                ),
                modifier = Modifier.testTag("confirm_add_reminder_button")
            ) {
                Text(if (isBn) "সংরক্ষণ" else "Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isBn) "বাতিল" else "Cancel", color = TextSecondary)
            }
        }
    )
}
