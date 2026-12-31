package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.AppLanguage
import com.example.domain.telemetry.DeviceTelemetry
import com.example.domain.voice.VoiceEngineState
import com.example.ui.theme.CobaltPulse
import com.example.ui.theme.DeepAbyss
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.MidnightNavy
import com.example.ui.theme.NeonCyanGlow
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun JarvisBootOverlay(
    telemetry: DeviceTelemetry,
    voiceState: VoiceEngineState,
    language: AppLanguage,
    onBootComplete: () -> Unit
) {
    var targetProgress by remember { mutableFloatStateOf(0.18f) }
    var stageMessage by remember {
        mutableStateOf(
            if (language == AppLanguage.BENGALI) "নিউরাল নেটওয়ার্ক চালু হচ্ছে..."
            else "Initializing Neural Networks..."
        )
    }

    val animatedProgress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = tween(durationMillis = 480),
        label = "boot_progress"
    )

    LaunchedEffect(Unit) {
        delay(450)
        targetProgress = 0.58f
        stageMessage = if (language == AppLanguage.BENGALI) {
            "ভয়েস ও মেমরি কোর সংযুক্ত হচ্ছে..."
        } else {
            "Linking Voice & Cloud Memory Core..."
        }
        delay(550)
        targetProgress = 1f
        stageMessage = if (language == AppLanguage.BENGALI) {
            "RC নিরাপত্তা গেট সক্রিয়..."
        } else {
            "RC Security & Safety Gate Secured..."
        }
        delay(500)
        onBootComplete()
    }

    val infiniteTransition = rememberInfiniteTransition(label = "boot_radar")
    val orbitAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 5200, easing = LinearEasing)
        ),
        label = "orbit_angle"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DeepAbyss)
            .clickable { onBootComplete() }
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 20.dp, vertical = 18.dp)
    ) {
        // Center Orbital Radar + R . C Branding
        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Canvas(modifier = Modifier.size(210.dp)) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val maxR = size.minDimension / 2f

                // Subtle radial cyan aura
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(ElectricCyan.copy(alpha = 0.16f), Color.Transparent),
                        center = center,
                        radius = maxR
                    ),
                    radius = maxR,
                    center = center
                )

                // Outer dashed orbital tracks
                val dashStroke = Stroke(
                    width = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))
                )
                drawCircle(
                    color = ElectricCyan.copy(alpha = 0.14f),
                    radius = maxR * 0.94f,
                    center = center,
                    style = Stroke(width = 1.dp.toPx())
                )
                drawCircle(
                    color = ElectricCyan.copy(alpha = 0.28f),
                    radius = maxR * 0.74f,
                    center = center,
                    style = Stroke(width = 1.2.dp.toPx())
                )
                drawCircle(
                    color = ElectricCyan.copy(alpha = 0.22f),
                    radius = maxR * 0.58f,
                    center = center,
                    style = dashStroke
                )

                // Core glowing cyan dual arcs
                val innerArcRadius = maxR * 0.44f
                val arcSize = Size(innerArcRadius * 2f, innerArcRadius * 2f)
                val arcTopLeft = Offset(center.x - innerArcRadius, center.y - innerArcRadius)
                drawArc(
                    color = NeonCyanGlow,
                    startAngle = orbitAngle,
                    sweepAngle = 210f,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round)
                )
                drawArc(
                    color = CobaltPulse,
                    startAngle = orbitAngle + 225f,
                    sweepAngle = 95f,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                )

                // Inner core ring
                drawCircle(
                    color = ElectricCyan.copy(alpha = 0.55f),
                    radius = maxR * 0.26f,
                    center = center,
                    style = Stroke(width = 1.5.dp.toPx())
                )

                // Orbiting luminous cyan nodes
                val nodeSpecs = listOf(
                    Triple(maxR * 0.74f, orbitAngle + 35f, 5.dp.toPx()),
                    Triple(maxR * 0.74f, orbitAngle + 155f, 5.dp.toPx()),
                    Triple(maxR * 0.58f, -orbitAngle * 1.2f + 90f, 4.dp.toPx())
                )
                nodeSpecs.forEach { (r, deg, dotR) ->
                    val rad = Math.toRadians(deg.toDouble())
                    val pt = Offset(
                        center.x + (r * cos(rad)).toFloat(),
                        center.y + (r * sin(rad)).toFloat()
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(NeonCyanGlow, Color.Transparent),
                            center = pt,
                            radius = dotR * 2.8f
                        ),
                        radius = dotR * 2.8f,
                        center = pt
                    )
                    drawCircle(color = Color.White, radius = dotR * 0.55f, center = pt)
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            Text(
                text = "R . C",
                style = MaterialTheme.typography.displaySmall.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 10.sp
                ),
                color = ElectricCyan,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "RESPONSIVE COMPANION INTELLIGENT SYSTEM",
                style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 2.sp),
                color = TextSecondary,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(20.dp))

            LinearProgressIndicator(
                progress = { animatedProgress },
                color = NeonCyanGlow,
                trackColor = MidnightNavy,
                modifier = Modifier
                    .width(230.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(999.dp))
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = stageMessage,
                style = MaterialTheme.typography.bodySmall,
                color = TextPrimary
            )
        }

        // Bottom Real Telemetry Footer (Left: SYSTEM STATUS, Right: AI MODULES)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = "SYSTEM STATUS",
                    style = MaterialTheme.typography.labelMedium,
                    color = ElectricCyan
                )
                Text(
                    text = "CPU ${telemetry.cpuUsagePercent}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextPrimary
                )
                Text(
                    text = "RAM ${(telemetry.ramFraction * 100).toInt()}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextPrimary
                )
                val thermalOrStorage = if (telemetry.deviceTempCelsius != null) {
                    "TEMP ${telemetry.deviceTempCelsius}°C"
                } else {
                    "STORAGE ${(telemetry.storageFraction * 100).toInt()}%"
                }
                Text(
                    text = thermalOrStorage,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextPrimary
                )
                Text(
                    text = if (telemetry.networkOnline) "NET ONLINE" else "NET OFFLINE",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (telemetry.networkOnline) StatusEmerald else StatusAmber
                )
            }

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = "AI MODULES",
                    style = MaterialTheme.typography.labelMedium,
                    color = ElectricCyan
                )
                Text(
                    text = "Neural Core ACTIVE",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextPrimary
                )
                Text(
                    text = if (voiceState.ttsReady) "Voice Engine READY" else "Voice Engine INIT",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (voiceState.ttsReady) TextPrimary else StatusAmber
                )
                Text(
                    text = "Cloud Memory SYNCED",
                    style = MaterialTheme.typography.labelSmall,
                    color = StatusAmber
                )
                Text(
                    text = "Security SECURED",
                    style = MaterialTheme.typography.labelSmall,
                    color = StatusEmerald
                )
            }
        }
    }
}
