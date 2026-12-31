package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryStd
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.AppLanguage
import com.example.data.model.RiskLevel
import com.example.domain.telemetry.DeviceTelemetry
import com.example.domain.telemetry.WeatherSnapshot
import com.example.ui.theme.BorderGlow
import com.example.ui.theme.CobaltPulse
import com.example.ui.theme.DeepAbyss
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.MidnightNavy
import com.example.ui.theme.NeonCyanGlow
import com.example.ui.theme.SlateBlueSurface
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusCrimson
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

/**
 * Signature J.A.R.V.I.S concentric dual-ring holographic orb with glowing cyan core sphere
 * matching the reference Home HUD screenshots.
 */
@Composable
fun JarvisPulseOrb(
    isListening: Boolean,
    isThinking: Boolean,
    isSpeaking: Boolean,
    rmsLevel: Float,
    modifier: Modifier = Modifier,
    size: Dp = 188.dp
) {
    val transition = rememberInfiniteTransition(label = "jarvis_orb")
    val rotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when {
                    isListening -> 1800
                    isThinking -> 2400
                    else -> 9500
                },
                easing = LinearEasing
            )
        ),
        label = "orb_rotation"
    )
    val breathe by transition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1700),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orb_breathe"
    )

    val ringColor = when {
        isListening -> NeonCyanGlow
        isSpeaking -> StatusEmerald
        isThinking -> CobaltPulse
        else -> ElectricCyan
    }

    Canvas(modifier = modifier.size(size)) {
        val center = Offset(this.size.width / 2f, this.size.height / 2f)
        val maxR = minOf(this.size.width, this.size.height) / 2f
        val pulseFactor = if (isListening) (1f + rmsLevel * 0.18f) else breathe

        // Deep ambient radial cyan aura
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    ringColor.copy(alpha = 0.28f),
                    CobaltPulse.copy(alpha = 0.12f),
                    Color.Transparent
                ),
                center = center,
                radius = maxR * 1.05f * pulseFactor
            ),
            radius = maxR * 1.05f * pulseFactor,
            center = center
        )

        // Outer luminous ring (matching Home_Page screenshot double ring)
        val outerR = maxR * 0.86f
        drawCircle(
            color = ringColor.copy(alpha = 0.24f),
            radius = outerR,
            center = center,
            style = Stroke(width = 7.dp.toPx())
        )
        drawCircle(
            color = ringColor.copy(alpha = 0.85f),
            radius = outerR,
            center = center,
            style = Stroke(width = 2.2.dp.toPx())
        )

        // Secondary middle concentric ring
        val midR = maxR * 0.72f
        drawCircle(
            color = CobaltPulse.copy(alpha = 0.20f),
            radius = midR,
            center = center,
            style = Stroke(width = 5.dp.toPx())
        )
        drawCircle(
            color = ringColor.copy(alpha = 0.65f),
            radius = midR,
            center = center,
            style = Stroke(width = 1.6.dp.toPx())
        )

        // Active telemetry sweep arc on listening / thinking / speaking
        if (isListening || isThinking || isSpeaking) {
            val sweepSize = Size(outerR * 2f, outerR * 2f)
            val sweepTopLeft = Offset(center.x - outerR, center.y - outerR)
            drawArc(
                color = NeonCyanGlow,
                startAngle = rotation,
                sweepAngle = 115f,
                useCenter = false,
                topLeft = sweepTopLeft,
                size = sweepSize,
                style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round)
            )
        }

        // Inner fine halo ring
        val innerR = maxR * 0.34f
        drawCircle(
            color = ringColor.copy(alpha = 0.32f),
            radius = innerR,
            center = center,
            style = Stroke(width = 1.dp.toPx())
        )

        // Center glowing cyan nucleus sphere
        val coreR = maxR * 0.17f * pulseFactor
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(ringColor.copy(alpha = 0.55f), Color.Transparent),
                center = center,
                radius = coreR * 2.4f
            ),
            radius = coreR * 2.4f,
            center = center
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFF8EF3FF), ringColor, CobaltPulse),
                center = center,
                radius = coreR
            ),
            radius = coreR,
            center = center
        )
    }
}

/**
 * Top R.C Telemetry Bar matching Home_Page_3e9c581c.png:
 * R.C + green online dot | Live Real Clock & Date | Live Weather | Battery % | EN/বাংলা | Control Center Gear
 */
@Composable
fun JarvisTopHeader(
    telemetry: DeviceTelemetry,
    weather: WeatherSnapshot,
    language: AppLanguage,
    statusColor: Color,
    onLanguageSelected: (AppLanguage) -> Unit,
    onWeatherClick: () -> Unit,
    onOpenControlCenter: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(DeepAbyss)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Left: R.C + Status dot
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "R . C",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 3.sp
                    ),
                    color = ElectricCyan
                )
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .size(9.dp)
                        .clip(CircleShape)
                        .background(statusColor)
                )
            }

            // Center: Real live clock + date + tappable live weather pill
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    if (telemetry.formattedTime.isNotBlank()) {
                        Text(
                            text = telemetry.formattedTime,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = TextPrimary
                        )
                    }
                    if (telemetry.formattedDate.isNotBlank()) {
                        Text(
                            text = telemetry.formattedDate,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                }

                // Real Open-Meteo Weather Badge
                val weatherText = when {
                    weather.temperatureC != null && weather.locationLabel.isNotBlank() ->
                        "${weather.temperatureC}°C ${weather.locationLabel.substringBefore(",")}"
                    weather.isLoading -> "--°C"
                    else -> "--°C"
                }
                Surface(
                    onClick = onWeatherClick,
                    shape = RoundedCornerShape(999.dp),
                    color = MidnightNavy,
                    border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.35f)),
                    modifier = Modifier.testTag("top_weather_badge")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Cloud,
                            contentDescription = "Live weather",
                            tint = ElectricCyan,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = weatherText,
                            style = MaterialTheme.typography.labelSmall,
                            color = ElectricCyan,
                            maxLines = 1
                        )
                    }
                }
            }

            // Right: Battery + EN/বাংলা + Control Center button
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (telemetry.batteryPercent >= 0) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(end = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.BatteryStd,
                            contentDescription = "Battery level",
                            tint = ElectricCyan,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "${telemetry.batteryPercent}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = ElectricCyan
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MidnightNavy,
                    border = BorderStroke(1.dp, BorderGlow)
                ) {
                    Row(modifier = Modifier.padding(2.dp)) {
                        AppLanguage.entries.forEach { lang ->
                            val selected = lang == language
                            Surface(
                                onClick = { onLanguageSelected(lang) },
                                shape = RoundedCornerShape(999.dp),
                                color = if (selected) ElectricCyan else Color.Transparent,
                                modifier = Modifier.testTag("lang_toggle_${lang.code}")
                            ) {
                                Text(
                                    text = lang.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) DeepAbyss else TextSecondary,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }

                IconButton(
                    onClick = onOpenControlCenter,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("top_control_center_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = "RC Control Center",
                        tint = ElectricCyan,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        HorizontalDivider(
            thickness = 1.dp,
            color = ElectricCyan.copy(alpha = 0.28f)
        )
    }
}

@Composable
fun StatusPill(
    text: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = color.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.55f)),
        modifier = modifier
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
fun RiskBadge(
    risk: RiskLevel,
    modifier: Modifier = Modifier
) {
    val color = when (risk) {
        RiskLevel.LOW -> StatusEmerald
        RiskLevel.MEDIUM -> CobaltPulse
        RiskLevel.HIGH -> StatusAmber
        RiskLevel.CRITICAL -> StatusCrimson
    }
    StatusPill(text = risk.name, color = color, modifier = modifier)
}

@Composable
fun HudEmptyState(
    icon: ImageVector,
    title: String,
    body: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MidnightNavy,
        border = BorderStroke(1.dp, BorderGlow.copy(alpha = 0.7f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = ElectricCyan.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.4f))
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(56.dp)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = ElectricCyan,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                textAlign = TextAlign.Center
            )
        }
    }
}
