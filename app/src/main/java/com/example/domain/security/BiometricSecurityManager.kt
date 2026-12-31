package com.example.domain.security

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

data class DeviceBiometricCapabilities(
    val faceHardwareSupported: Boolean,
    val weakBiometricEnrolled: Boolean,
    val biometricOrDeviceCredentialAvailable: Boolean,
    val faceStatusMessageEn: String,
    val faceStatusMessageBn: String,
    val biometricStatusMessageEn: String,
    val biometricStatusMessageBn: String
)

object BiometricSecurityManager {

    fun inspectCapabilities(context: Context): DeviceBiometricCapabilities {
        val pm = context.packageManager
        val faceFeature = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            pm.hasSystemFeature(PackageManager.FEATURE_FACE)
        } else {
            false
        }

        val biometricManager = BiometricManager.from(context)
        val weakResult = biometricManager.canAuthenticate(BIOMETRIC_WEAK)
        val combinedResult = biometricManager.canAuthenticate(BIOMETRIC_STRONG or BIOMETRIC_WEAK or DEVICE_CREDENTIAL)

        val weakEnrolled = weakResult == BiometricManager.BIOMETRIC_SUCCESS
        val anyLockAvailable = combinedResult == BiometricManager.BIOMETRIC_SUCCESS

        val faceMsgEn = when {
            faceFeature && weakEnrolled -> "Face biometric sensor ready"
            !faceFeature -> "No Face Unlock sensor detected on this device"
            weakResult == BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> "No Face profile enrolled in Android Settings"
            else -> "Face recognition hardware unavailable"
        }
        val faceMsgBn = when {
            faceFeature && weakEnrolled -> "ফেস বায়োমেট্রিক সেন্সর প্রস্তুত"
            !faceFeature -> "এই ডিভাইসে ফেস আনলক সেন্সর নেই"
            weakResult == BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> "Android সেটিংসে ফেস যুক্ত করা নেই"
            else -> "ফেস রিকগনিশন হার্ডওয়্যার উপলব্ধ নয়"
        }

        val bioMsgEn = when {
            anyLockAvailable -> "Device biometric or screen lock ready"
            combinedResult == BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> "Enroll fingerprint, face, or screen PIN in Android Settings"
            else -> "Biometric authentication unavailable on this device"
        }
        val bioMsgBn = when {
            anyLockAvailable -> "বায়োমেট্রিক বা স্ক্রিন লক প্রস্তুত"
            combinedResult == BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> "Android সেটিংসে ফিঙ্গারপ্রিন্ট বা পিন যুক্ত করুন"
            else -> "এই ডিভাইসে বায়োমেট্রিক লক উপলব্ধ নয়"
        }

        return DeviceBiometricCapabilities(
            faceHardwareSupported = faceFeature,
            weakBiometricEnrolled = weakEnrolled,
            biometricOrDeviceCredentialAvailable = anyLockAvailable,
            faceStatusMessageEn = faceMsgEn,
            faceStatusMessageBn = faceMsgBn,
            biometricStatusMessageEn = bioMsgEn,
            biometricStatusMessageBn = bioMsgBn
        )
    }

    fun authenticate(
        activity: FragmentActivity,
        title: String,
        subtitle: String,
        allowDeviceCredential: Boolean,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val executor = ContextCompat.getMainExecutor(activity)
        val prompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    super.onAuthenticationSucceeded(result)
                    onSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    super.onAuthenticationError(errorCode, errString)
                    onError(errString.toString())
                }

                override fun onAuthenticationFailed() {
                    super.onAuthenticationFailed()
                }
            }
        )

        val builder = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setConfirmationRequired(false)

        if (allowDeviceCredential && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            builder.setAllowedAuthenticators(BIOMETRIC_STRONG or BIOMETRIC_WEAK or DEVICE_CREDENTIAL)
        } else if (allowDeviceCredential) {
            builder.setAllowedAuthenticators(BIOMETRIC_WEAK or DEVICE_CREDENTIAL)
        } else {
            builder.setAllowedAuthenticators(BIOMETRIC_WEAK)
            builder.setNegativeButtonText("Cancel")
        }

        try {
            prompt.authenticate(builder.build())
        } catch (e: Exception) {
            onError(e.localizedMessage ?: "Biometric authentication could not start.")
        }
    }
}
