package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import com.example.core.AppLanguage
import com.example.domain.security.BiometricSecurityManager
import com.example.ui.theme.ControlButtonBlue
import com.example.ui.theme.DeepAbyss
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.MidnightNavy
import com.example.ui.theme.NeonCyanGlow
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.TextSecondary

@Composable
fun RcSecurityLockOverlay(
    language: AppLanguage,
    facePreferred: Boolean,
    onUnlocked: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    val isBn = language == AppLanguage.BENGALI
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun launchPrompt() {
        val host = activity ?: return
        errorMessage = null
        BiometricSecurityManager.authenticate(
            activity = host,
            title = if (isBn) "RC আনলক করুন" else "Unlock RC",
            subtitle = if (facePreferred) {
                if (isBn) "ফেস বা বায়োমেট্রিক দিয়ে পরিচয় যাচাই করুন" else "Verify with Face or Biometric to access RC"
            } else {
                if (isBn) "বায়োমেট্রিক বা ডিভাইস লক দিয়ে প্রবেশ করুন" else "Authenticate with Biometric or Device Lock"
            },
            allowDeviceCredential = true,
            onSuccess = onUnlocked,
            onError = { err -> errorMessage = err }
        )
    }

    LaunchedEffect(Unit) {
        launchPrompt()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DeepAbyss)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MidnightNavy,
            border = BorderStroke(1.5.dp, ElectricCyan.copy(alpha = 0.55f)),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp)
                .testTag("rc_security_lock_overlay")
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                JarvisPulseOrb(
                    isListening = false,
                    isThinking = false,
                    isSpeaking = false,
                    rmsLevel = 0f,
                    size = 128.dp
                )
                Text(
                    text = "R . C",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        letterSpacing = 8.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = NeonCyanGlow
                )
                Text(
                    text = if (isBn) "নিরাপত্তা লক সক্রিয় আছে" else "Security Lock Active",
                    style = MaterialTheme.typography.titleMedium,
                    color = ElectricCyan
                )
                Text(
                    text = if (isBn) {
                        "RC ওয়ার্কস্পেসে প্রবেশ করতে আপনার বায়োমেট্রিক বা স্ক্রিন লক যাচাই করুন।"
                    } else {
                        "Verify your Face, Biometric, or Device Lock to enter your RC workspace."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    textAlign = TextAlign.Center
                )

                if (errorMessage != null) {
                    Text(
                        text = errorMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = StatusAmber,
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                Button(
                    onClick = { launchPrompt() },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ControlButtonBlue,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("rc_unlock_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Fingerprint,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isBn) "আনলক করুন" else "Authenticate to Unlock",
                        style = MaterialTheme.typography.titleSmall
                    )
                }
            }
        }
    }
}
