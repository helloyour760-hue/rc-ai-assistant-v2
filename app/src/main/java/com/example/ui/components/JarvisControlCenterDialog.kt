package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.fragment.app.FragmentActivity
import com.example.core.AppLanguage
import com.example.data.local.RcSecurityPrefs
import com.example.domain.security.BiometricSecurityManager
import com.example.domain.voice.VoicePersonality
import com.example.ui.theme.BorderGlow
import com.example.ui.theme.ControlButtonBlue
import com.example.ui.theme.DeepAbyss
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElevatedConsole
import com.example.ui.theme.MidnightNavy
import com.example.ui.theme.SlateBlueSurface
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusCrimson
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.StatusEmeraldContainer
import com.example.ui.theme.StatusViolet
import com.example.ui.theme.SubtleDivider
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun JarvisControlCenterDialog(
    language: AppLanguage,
    ttsAutoSpeak: Boolean,
    voicePersonality: VoicePersonality,
    securityPrefs: RcSecurityPrefs,
    weatherCity: String,
    userName: String,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSetAutoSpeak: (Boolean) -> Unit,
    onSelectVoicePersonality: (VoicePersonality) -> Unit,
    onSetFaceRecognition: (Boolean) -> Unit,
    onSetBiometricAuth: (Boolean) -> Unit,
    onUpdateWeatherCity: (String) -> Unit,
    onSignOut: () -> Unit,
    onDismiss: () -> Unit
) {
    val isBn = language == AppLanguage.BENGALI
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    val capabilities = remember(context) { BiometricSecurityManager.inspectCapabilities(context) }

    var securityFeedback by remember { mutableStateOf<String?>(null) }
    var cityInput by remember(weatherCity) { mutableStateOf(weatherCity) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MidnightNavy,
            border = BorderStroke(1.5.dp, ElectricCyan.copy(alpha = 0.55f)),
            tonalElevation = 12.dp,
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 480.dp)
                .testTag("control_center_dialog")
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Header: Settings icon + RC Control Center + Red Close Button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = null,
                            tint = ElectricCyan,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = if (isBn) "RC কন্ট্রোল সেন্টার" else "RC Control Center",
                            style = MaterialTheme.typography.headlineSmall,
                            color = ElectricCyan
                        )
                    }

                    Surface(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(10.dp),
                        color = StatusCrimson,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("close_control_center")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Close",
                                tint = TextPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                HorizontalDivider(color = SubtleDivider)

                if (securityFeedback != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFF281C08),
                        border = BorderStroke(1.dp, StatusAmber.copy(alpha = 0.65f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = securityFeedback.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = StatusAmber,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                // 1. Face Recognition Security (exact screenshot 1 module 1 — real Android Biometric/Face check)
                ControlModuleCard(
                    icon = Icons.Default.Face,
                    iconTint = StatusAmber,
                    title = if (isBn) "ফেস রিকগনিশন নিরাপত্তা" else "Face Recognition Security",
                    statusLabel = if (isBn) "অবস্থা:" else "Status:",
                    statusValue = if (securityPrefs.faceRecognitionEnabled) {
                        if (isBn) "চালু" else "Enabled"
                    } else {
                        if (isBn) "বন্ধ" else "Disabled"
                    },
                    statusBadgeBg = if (securityPrefs.faceRecognitionEnabled) StatusEmeraldContainer else Color(0xFF2D1B28),
                    statusBadgeColor = if (securityPrefs.faceRecognitionEnabled) StatusEmerald else TextSecondary,
                    subtitleNote = if (isBn) capabilities.faceStatusMessageBn else capabilities.faceStatusMessageEn
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ControlActionPillButton(
                            text = if (isBn) "চালু করুন" else "Enable",
                            icon = Icons.Default.Check,
                            selected = securityPrefs.faceRecognitionEnabled,
                            onClick = {
                                securityFeedback = null
                                if (!capabilities.faceHardwareSupported || !capabilities.weakBiometricEnrolled) {
                                    securityFeedback = if (isBn) capabilities.faceStatusMessageBn else capabilities.faceStatusMessageEn
                                } else if (activity != null) {
                                    BiometricSecurityManager.authenticate(
                                        activity = activity,
                                        title = if (isBn) "RC ফেস নিরাপত্তা সক্রিয় করুন" else "Enable RC Face Recognition",
                                        subtitle = if (isBn) "আপনার পরিচয় যাচাই করুন" else "Verify your identity to enable Face lock",
                                        allowDeviceCredential = false,
                                        onSuccess = {
                                            securityFeedback = null
                                            onSetFaceRecognition(true)
                                        },
                                        onError = { err -> securityFeedback = err }
                                    )
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("control_face_enable")
                        )
                        ControlActionPillButton(
                            text = if (isBn) "বন্ধ করুন" else "Disable",
                            icon = Icons.Default.Close,
                            selected = !securityPrefs.faceRecognitionEnabled,
                            onClick = {
                                securityFeedback = null
                                onSetFaceRecognition(false)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("control_face_disable")
                        )
                    }
                }

                // 2. Biometric Authentication (exact screenshot 1 module 2 — real Android BiometricPrompt)
                ControlModuleCard(
                    icon = Icons.Default.Fingerprint,
                    iconTint = StatusAmber,
                    title = if (isBn) "বায়োমেট্রিক অথেনটিকেশন" else "Biometric Authentication",
                    statusLabel = if (isBn) "অবস্থা:" else "Status:",
                    statusValue = if (securityPrefs.biometricAuthEnabled) {
                        if (isBn) "চালু" else "Enabled"
                    } else {
                        if (isBn) "বন্ধ" else "Disabled"
                    },
                    statusBadgeBg = if (securityPrefs.biometricAuthEnabled) StatusEmeraldContainer else Color(0xFF10312A),
                    statusBadgeColor = if (securityPrefs.biometricAuthEnabled) StatusEmerald else TextSecondary,
                    subtitleNote = if (isBn) capabilities.biometricStatusMessageBn else capabilities.biometricStatusMessageEn
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ControlActionPillButton(
                            text = if (isBn) "চালু করুন" else "Enable",
                            icon = Icons.Default.Check,
                            selected = securityPrefs.biometricAuthEnabled,
                            onClick = {
                                securityFeedback = null
                                if (!capabilities.biometricOrDeviceCredentialAvailable) {
                                    securityFeedback = if (isBn) capabilities.biometricStatusMessageBn else capabilities.biometricStatusMessageEn
                                } else if (activity != null) {
                                    BiometricSecurityManager.authenticate(
                                        activity = activity,
                                        title = if (isBn) "RC বায়োমেট্রিক লক সক্রিয় করুন" else "Enable RC Biometric Lock",
                                        subtitle = if (isBn) "ফিঙ্গারপ্রিন্ট, ফেস বা পিন দিয়ে যাচাই করুন" else "Verify using fingerprint, face, or screen lock",
                                        allowDeviceCredential = true,
                                        onSuccess = {
                                            securityFeedback = null
                                            onSetBiometricAuth(true)
                                        },
                                        onError = { err -> securityFeedback = err }
                                    )
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("control_biometric_enable")
                        )
                        ControlActionPillButton(
                            text = if (isBn) "বন্ধ করুন" else "Disable",
                            icon = Icons.Default.Close,
                            selected = !securityPrefs.biometricAuthEnabled,
                            onClick = {
                                securityFeedback = null
                                onSetBiometricAuth(false)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("control_biometric_disable")
                        )
                    }
                }

                // 3. Voice Personality (exact screenshot 1 module 3 — Male / Female)
                ControlModuleCard(
                    icon = Icons.Default.RecordVoiceOver,
                    iconTint = StatusViolet,
                    title = if (isBn) "ভয়েস ব্যক্তিত্ব" else "Voice Personality",
                    statusLabel = if (isBn) "বর্তমান ভয়েস:" else "Current Voice:",
                    statusValue = if (isBn) voicePersonality.labelBn else voicePersonality.labelEn,
                    statusBadgeBg = Color(0xFF1D1A3B),
                    statusBadgeColor = Color(0xFFA7B8FF)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ControlActionPillButton(
                            text = if (isBn) "পুরুষ ভয়েস" else "Male Voice",
                            icon = null,
                            selected = voicePersonality == VoicePersonality.MALE,
                            onClick = { onSelectVoicePersonality(VoicePersonality.MALE) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("control_voice_male")
                        )
                        ControlActionPillButton(
                            text = if (isBn) "নারী ভয়েস" else "Female Voice",
                            icon = null,
                            selected = voicePersonality == VoicePersonality.FEMALE,
                            onClick = { onSelectVoicePersonality(VoicePersonality.FEMALE) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("control_voice_female")
                        )
                    }
                }

                // 4. Live Weather City (real Open-Meteo telemetry for top HUD bar)
                ControlModuleCard(
                    icon = Icons.Default.Cloud,
                    iconTint = ElectricCyan,
                    title = if (isBn) "লাইভ আবহাওয়া লোকেশন" else "Live Weather City",
                    statusLabel = if (isBn) "শহর:" else "Location:",
                    statusValue = weatherCity,
                    statusBadgeBg = Color(0xFF0A263D),
                    statusBadgeColor = ElectricCyan
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = cityInput,
                            onValueChange = { if (it.length <= 50) cityInput = it },
                            placeholder = { Text("e.g. Dhaka, Belgaum, London", color = TextMuted) },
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
                                .weight(1f)
                                .testTag("control_weather_city_input")
                        )
                        Button(
                            onClick = {
                                if (cityInput.isNotBlank()) {
                                    onUpdateWeatherCity(cityInput.trim())
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ControlButtonBlue,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .height(52.dp)
                                .testTag("control_weather_city_save")
                        ) {
                            Text(if (isBn) "সেট" else "Set")
                        }
                    }
                }

                // 5. Voice Auto-Speak (TTS)
                ControlModuleCard(
                    icon = Icons.AutoMirrored.Filled.VolumeUp,
                    iconTint = ElectricCyan,
                    title = if (isBn) "ভয়েস উত্তর (Android TTS)" else "Voice Auto-Reply (TTS)",
                    statusLabel = if (isBn) "অবস্থা:" else "Status:",
                    statusValue = if (ttsAutoSpeak) {
                        if (isBn) "চালু" else "Enabled"
                    } else {
                        if (isBn) "বন্ধ" else "Disabled"
                    },
                    statusBadgeBg = if (ttsAutoSpeak) StatusEmeraldContainer else Color(0xFF2B1826),
                    statusBadgeColor = if (ttsAutoSpeak) StatusEmerald else TextSecondary
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ControlActionPillButton(
                            text = if (isBn) "চালু করুন" else "Enable",
                            icon = Icons.Default.Check,
                            selected = ttsAutoSpeak,
                            onClick = { onSetAutoSpeak(true) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("control_tts_enable")
                        )
                        ControlActionPillButton(
                            text = if (isBn) "বন্ধ করুন" else "Disable",
                            icon = Icons.Default.Close,
                            selected = !ttsAutoSpeak,
                            onClick = { onSetAutoSpeak(false) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("control_tts_disable")
                        )
                    }
                }

                // 6. Language Selection (English / বাংলা)
                ControlModuleCard(
                    icon = Icons.Default.Language,
                    iconTint = ElectricCyan,
                    title = if (isBn) "ভাষা (Language)" else "Interface & Voice Language",
                    statusLabel = if (isBn) "সক্রিয় ভাষা:" else "Active:",
                    statusValue = if (language == AppLanguage.BENGALI) "বাংলা" else "English",
                    statusBadgeBg = StatusEmeraldContainer,
                    statusBadgeColor = StatusEmerald
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ControlActionPillButton(
                            text = "English",
                            icon = null,
                            selected = language == AppLanguage.ENGLISH,
                            onClick = { onSelectLanguage(AppLanguage.ENGLISH) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("control_lang_en")
                        )
                        ControlActionPillButton(
                            text = "বাংলা",
                            icon = null,
                            selected = language == AppLanguage.BENGALI,
                            onClick = { onSelectLanguage(AppLanguage.BENGALI) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("control_lang_bn")
                        )
                    }
                }

                // 7. Safety Approval Gate (Always Enforced)
                ControlModuleCard(
                    icon = Icons.Default.Shield,
                    iconTint = StatusEmerald,
                    title = if (isBn) "নিরাপত্তা অনুমোদন গেট" else "Action Safety Approval Gate",
                    statusLabel = if (isBn) "সুরক্ষা:" else "Protection:",
                    statusValue = if (isBn) "সর্বদা সক্রিয়" else "Always Enforced",
                    statusBadgeBg = StatusEmeraldContainer,
                    statusBadgeColor = StatusEmerald
                ) {
                    Text(
                        text = if (isBn) {
                            "পেমেন্ট, মেসেজ পাঠানো, ফাইল ডিলিট এবং অ্যাকাউন্ট পরিবর্তন সবসময় আপনার স্পষ্ট অনুমোদন ছাড়া ব্লক থাকে।"
                        } else {
                            "Payments, messages, file deletions, and account changes are strictly blocked unless explicitly approved."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }

                // 8. Account & Session
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = SlateBlueSurface,
                    border = BorderStroke(1.dp, BorderGlow.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isBn) "সংযুক্ত অ্যাকাউন্ট" else "Connected Account",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = userName,
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                onDismiss()
                                onSignOut()
                            },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, StatusCrimson.copy(alpha = 0.7f)),
                            modifier = Modifier
                                .height(44.dp)
                                .testTag("control_sign_out_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                contentDescription = null,
                                tint = StatusCrimson,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isBn) "সাইন আউট" else "Sign Out",
                                color = StatusCrimson
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ControlModuleCard(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    statusLabel: String,
    statusValue: String,
    statusBadgeBg: Color,
    statusBadgeColor: Color,
    subtitleNote: String? = null,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = SlateBlueSurface,
        border = BorderStroke(1.dp, BorderGlow.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = statusLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = statusBadgeBg,
                    border = BorderStroke(0.5.dp, statusBadgeColor.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = statusValue,
                        style = MaterialTheme.typography.labelSmall,
                        color = statusBadgeColor,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
            if (!subtitleNote.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = subtitleNote,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
private fun ControlActionPillButton(
    text: String,
    icon: ImageVector?,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (selected) ControlButtonBlue else ElevatedConsole,
            contentColor = if (selected) Color.White else TextSecondary
        ),
        border = if (selected) null else BorderStroke(1.dp, BorderGlow.copy(alpha = 0.6f)),
        modifier = modifier.height(48.dp)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1
        )
    }
}
