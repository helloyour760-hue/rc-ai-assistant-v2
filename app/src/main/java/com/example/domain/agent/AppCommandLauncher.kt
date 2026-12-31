package com.example.domain.agent

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.AlarmClock
import android.provider.Settings

sealed interface LocalCommandResult {
    data object NotLocalCommand : LocalCommandResult
    data class Executed(val replyEn: String, val replyBn: String) : LocalCommandResult
    data class Unavailable(val replyEn: String, val replyBn: String) : LocalCommandResult
}

/**
 * Handles safe, read-only local Android app-launch voice/text commands such as
 * "open youtube", "open calculator", "open calendar", "open clock", "open notes", or "open settings".
 * Honestly reports when an app is not installed and NEVER fakes execution.
 */
object AppCommandLauncher {

    private val openCommandRegex = Regex(
        pattern = "^(?:please\\s+)?(?:rc\\s+)?(?:open|launch|start)\\s+(.+)$",
        option = RegexOption.IGNORE_CASE
    )

    fun tryHandleOpenCommand(context: Context, rawText: String): LocalCommandResult {
        val match = openCommandRegex.find(rawText.trim()) ?: return LocalCommandResult.NotLocalCommand
        val targetRaw = match.groupValues.getOrNull(1)?.trim().orEmpty()
        if (targetRaw.isEmpty()) return LocalCommandResult.NotLocalCommand

        val target = targetRaw.lowercase()
        val pm = context.packageManager

        return when {
            target.contains("youtube") -> {
                val ytIntent = pm.getLaunchIntentForPackage("com.google.android.youtube")
                    ?: Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com"))
                launchSafely(
                    context = context,
                    intent = ytIntent,
                    appNameEn = "YouTube",
                    appNameBn = "YouTube"
                )
            }

            target.contains("calculator") || target.contains("calc") -> {
                val calcIntent = pm.getLaunchIntentForPackage("com.google.android.calculator")
                    ?: pm.getLaunchIntentForPackage("com.android.calculator2")
                    ?: Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALCULATOR)
                launchSafely(
                    context = context,
                    intent = calcIntent,
                    appNameEn = "Calculator",
                    appNameBn = "ক্যালকুলেটর"
                )
            }

            target.contains("calendar") -> {
                val calIntent = pm.getLaunchIntentForPackage("com.google.android.calendar")
                    ?: Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALENDAR)
                launchSafely(
                    context = context,
                    intent = calIntent,
                    appNameEn = "Calendar",
                    appNameBn = "ক্যালেন্ডার"
                )
            }

            target.contains("clock") || target.contains("alarm") -> {
                val clockIntent = pm.getLaunchIntentForPackage("com.google.android.deskclock")
                    ?: Intent(AlarmClock.ACTION_SHOW_ALARMS)
                launchSafely(
                    context = context,
                    intent = clockIntent,
                    appNameEn = "Clock",
                    appNameBn = "ঘড়ি"
                )
            }

            target.contains("browser") || target.contains("chrome") || target.contains("google") -> {
                val webIntent = pm.getLaunchIntentForPackage("com.android.chrome")
                    ?: Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com"))
                launchSafely(
                    context = context,
                    intent = webIntent,
                    appNameEn = "Browser",
                    appNameBn = "ব্রাউজার"
                )
            }

            target.contains("settings") -> {
                launchSafely(
                    context = context,
                    intent = Intent(Settings.ACTION_SETTINGS),
                    appNameEn = "Android Settings",
                    appNameBn = "ডিভাইস সেটিংস"
                )
            }

            target.contains("notepad") || target.contains("notes") || target.contains("keep") -> {
                val keepIntent = pm.getLaunchIntentForPackage("com.google.android.keep")
                if (keepIntent != null) {
                    launchSafely(
                        context = context,
                        intent = keepIntent,
                        appNameEn = "Google Keep Notes",
                        appNameBn = "নোটস অ্যাপ"
                    )
                } else {
                    LocalCommandResult.Unavailable(
                        replyEn = "No Notes / Notepad app (such as Google Keep) is installed on this Android device, so I did not open it. You can save notes directly in RC's Memory tab.",
                        replyBn = "এই Android ডিভাইসে কোনো নোটপ্যাড বা Google Keep অ্যাপ ইনস্টল করা নেই, তাই এটি খোলা যায়নি। আপনি সরাসরি RC-এর মেমরি ট্যাবে নোট সংরক্ষণ করতে পারেন।"
                    )
                }
            }

            else -> LocalCommandResult.NotLocalCommand
        }
    }

    private fun launchSafely(
        context: Context,
        intent: Intent,
        appNameEn: String,
        appNameBn: String
    ): LocalCommandResult {
        return try {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            LocalCommandResult.Executed(
                replyEn = "Opened $appNameEn successfully.",
                replyBn = "$appNameBn সফলভাবে খোলা হয়েছে।"
            )
        } catch (_: Exception) {
            LocalCommandResult.Unavailable(
                replyEn = "$appNameEn is not available or installed on this device, so it was not opened.",
                replyBn = "এই ডিভাইসে $appNameBn উপলব্ধ নয়, তাই এটি খোলা সম্ভব হয়নি।"
            )
        }
    }
}
