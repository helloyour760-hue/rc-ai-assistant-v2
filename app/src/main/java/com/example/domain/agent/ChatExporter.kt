package com.example.domain.agent

import android.content.Context
import android.content.Intent
import com.example.data.model.ChatMessage
import com.example.data.model.MessageRole
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ChatExporter {

    fun exportChatViaShareSheet(context: Context, messages: List<ChatMessage>): Boolean {
        if (messages.isEmpty()) return false
        val formatter = SimpleDateFormat("yyyy-MM-dd h:mm a", Locale.US)
        val transcript = buildString {
            appendLine("=== RC Conversation Export ===")
            appendLine("Exported: ${formatter.format(Date())}")
            appendLine()
            messages.forEach { msg ->
                val sender = if (MessageRole.safeValueOf(msg.role) == MessageRole.USER) "USER" else "RC"
                val stamp = formatter.format(msg.createdAt?.toDate() ?: Date())
                appendLine("[$stamp] $sender:")
                appendLine(msg.content)
                appendLine()
            }
        }

        return try {
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "RC Conversation Transcript")
                putExtra(Intent.EXTRA_TEXT, transcript)
            }
            val chooser = Intent.createChooser(shareIntent, "Export RC Chat").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        } catch (_: Exception) {
            false
        }
    }
}
