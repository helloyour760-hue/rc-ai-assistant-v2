package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.voice.VoicePersonality
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.rcPrefsDataStore by preferencesDataStore(name = "jarvis_local_prefs")

data class RcSecurityPrefs(
    val faceRecognitionEnabled: Boolean = false,
    val biometricAuthEnabled: Boolean = false
)

class LocalPreferencesStore(private val appContext: Context) {
    private val voicePersonalityKey = stringPreferencesKey("voice_personality")
    private val faceRecognitionKey = booleanPreferencesKey("face_recognition_enabled")
    private val biometricAuthKey = booleanPreferencesKey("biometric_auth_enabled")
    private val weatherCityKey = stringPreferencesKey("weather_city")

    val voicePersonalityFlow: Flow<VoicePersonality> =
        appContext.rcPrefsDataStore.data.map { prefs ->
            VoicePersonality.fromName(prefs[voicePersonalityKey])
        }

    val securityPrefsFlow: Flow<RcSecurityPrefs> =
        appContext.rcPrefsDataStore.data.map { prefs ->
            RcSecurityPrefs(
                faceRecognitionEnabled = prefs[faceRecognitionKey] ?: false,
                biometricAuthEnabled = prefs[biometricAuthKey] ?: false
            )
        }

    val weatherCityFlow: Flow<String> =
        appContext.rcPrefsDataStore.data.map { prefs ->
            prefs[weatherCityKey]?.takeIf { it.isNotBlank() } ?: "Dhaka"
        }

    suspend fun setVoicePersonality(personality: VoicePersonality) {
        appContext.rcPrefsDataStore.edit { prefs ->
            prefs[voicePersonalityKey] = personality.name
        }
    }

    suspend fun setFaceRecognitionEnabled(enabled: Boolean) {
        appContext.rcPrefsDataStore.edit { prefs ->
            prefs[faceRecognitionKey] = enabled
        }
    }

    suspend fun setBiometricAuthEnabled(enabled: Boolean) {
        appContext.rcPrefsDataStore.edit { prefs ->
            prefs[biometricAuthKey] = enabled
        }
    }

    suspend fun setWeatherCity(city: String) {
        val clean = city.trim().take(60)
        if (clean.isNotEmpty()) {
            appContext.rcPrefsDataStore.edit { prefs ->
                prefs[weatherCityKey] = clean
            }
        }
    }
}
